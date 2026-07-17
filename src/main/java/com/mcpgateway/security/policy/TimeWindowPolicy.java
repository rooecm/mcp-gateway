package com.mcpgateway.security.policy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.entity.SecurityPolicyEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Time-window policy restricting tool invocations to a specific daily period.
 * <p>
 * <b>Config JSON</b>:
 * <pre>{@code {"start": "09:00", "end": "18:00", "timezone": "Asia/Shanghai"}}</pre>
 * <p>
 * The current time (in the specified timezone) must fall within the inclusive
 * range {@code [start, end]}. If {@code timezone} is omitted the system default
 * zone is used. Overnight windows (e.g. {@code 22:00}–{@code 06:00}) are
 * supported: a request is allowed if the current time is after {@code start}
 * <em>or</em> before {@code end}.
 *
 * @see SecurityPolicy
 */
@Component
public class TimeWindowPolicy implements SecurityPolicy {

    /** Thread-safe JSON parser for reading the policy {@code config} field. */
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getType() {
        return "TIME_WINDOW";
    }

    @Override
    public Mono<PolicyResult> evaluate(PolicyEvaluationContext context, SecurityPolicyEntity policyEntity) {
        LocalTime startTime;
        LocalTime endTime;
        ZoneId zoneId;
        try {
            JsonNode config = objectMapper.readTree(policyEntity.getConfig());
            String startStr = config.has("start") ? config.get("start").asText() : null;
            String endStr = config.has("end") ? config.get("end").asText() : null;
            String timezoneStr = config.has("timezone") ? config.get("timezone").asText() : null;

            if (startStr == null || endStr == null) {
                return Mono.just(PolicyResult.allowed());
            }

            startTime = LocalTime.parse(startStr);
            endTime = LocalTime.parse(endStr);

            zoneId = resolveZoneId(timezoneStr);
        } catch (Exception e) {
            return Mono.just(PolicyResult.allowed());
        }

        LocalTime currentTime = ZonedDateTime.now(zoneId).toLocalTime();

        boolean inWindow;
        if (startTime.isBefore(endTime)) {
            // Normal window, e.g. 09:00 – 18:00
            inWindow = !currentTime.isBefore(startTime) && !currentTime.isAfter(endTime);
        } else {
            // Overnight window, e.g. 22:00 – 06:00
            inWindow = !currentTime.isBefore(startTime) || !currentTime.isAfter(endTime);
        }

        if (inWindow) {
            return Mono.just(PolicyResult.allowed());
        }
        return Mono.just(PolicyResult.denied(
                "Current time " + currentTime + " is outside allowed window "
                        + startTime + "-" + endTime + " (" + zoneId + ")"));
    }

    /**
     * Resolves a timezone string to a {@link ZoneId}, falling back to the system
     * default if the string is blank or invalid.
     *
     * @param timezoneStr the timezone string (e.g. {@code "Asia/Shanghai"})
     * @return the resolved {@code ZoneId}
     */
    private ZoneId resolveZoneId(String timezoneStr) {
        if (timezoneStr != null && !timezoneStr.isBlank()) {
            try {
                return ZoneId.of(timezoneStr);
            } catch (Exception e) {
                // fall through to system default
            }
        }
        return ZoneId.systemDefault();
    }
}
