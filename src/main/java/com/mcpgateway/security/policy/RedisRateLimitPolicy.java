package com.mcpgateway.security.policy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.entity.SecurityPolicyEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Rate-limiting policy backed by Redis with an in-memory fallback.
 * <p>
 * <b>Config JSON</b>: {@code {"maxRequests": 100, "windowSeconds": 60}}
 * <p>
 * Uses a simplified Token-Bucket algorithm implemented as a Lua script:
 * <ol>
 *     <li>{@code INCR} the counter key</li>
 *     <li>If the counter is 1 (first request in the window), set the TTL</li>
 *     <li>Return {@code 1} if under the limit, {@code 0} otherwise</li>
 * </ol>
 * <p>
 * If {@link ReactiveStringRedisTemplate} is not available (Redis not configured)
 * or a Redis operation fails, evaluation degrades gracefully to an in-memory
 * counter using {@link ConcurrentHashMap} with {@link AtomicLong} values and a
 * best-effort time-window cleanup.
 *
 * @see SecurityPolicy
 */
@Component
public class RedisRateLimitPolicy implements SecurityPolicy {

    /** Lua script implementing a fixed-window counter (Token Bucket simplified). */
    private static final String LUA_SCRIPT = """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[2])
            end
            if tonumber(current) <= tonumber(ARGV[1]) then
                return 1
            else
                return 0
            end
            """;

    /** Pre-compiled, reusable Redis script instance returning a {@link Long}. */
    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT =
            new DefaultRedisScript<>(LUA_SCRIPT, Long.class);

    /**
     * Reactive Redis template for executing the rate-limit script.
     * Injected optionally — when Redis is unavailable the in-memory fallback
     * is used instead.
     */
    @Autowired(required = false)
    private ReactiveStringRedisTemplate redisTemplate;

    /** Thread-safe JSON parser for reading the policy {@code config} field. */
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ── In-memory fallback ──────────────────────────────────────────────

    /** Key → current request count within the active window. */
    private final ConcurrentHashMap<String, AtomicLong> inMemoryCounters = new ConcurrentHashMap<>();

    /** Key → epoch-millis timestamp when the current window started. */
    private final ConcurrentHashMap<String, Long> inMemoryWindowStarts = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "RATE_LIMIT";
    }

    @Override
    public Mono<PolicyResult> evaluate(PolicyEvaluationContext context, SecurityPolicyEntity policyEntity) {
        int maxRequests;
        int windowSeconds;
        try {
            JsonNode config = objectMapper.readTree(policyEntity.getConfig());
            maxRequests = config.get("maxRequests").asInt();
            windowSeconds = config.get("windowSeconds").asInt();
        } catch (Exception e) {
            // Cannot parse config — allow the request rather than blocking it
            return Mono.just(PolicyResult.allowed());
        }

        String key = "ratelimit:" + context.getApiKeyId() + ":" + context.getToolId();

        if (redisTemplate != null) {
            return redisTemplate.execute(
                            RATE_LIMIT_SCRIPT,
                            List.of(key),
                            String.valueOf(maxRequests),
                            String.valueOf(windowSeconds))
                    .next()
                    .map(result -> (result != null && result > 0)
                            ? PolicyResult.allowed()
                            : PolicyResult.denied("Rate limit exceeded"))
                    .onErrorResume(e -> evaluateInMemory(key, maxRequests, windowSeconds));
        }
        return evaluateInMemory(key, maxRequests, windowSeconds);
    }

    /**
     * In-memory rate-limit fallback using a sliding-window counter.
     * <p>
     * This is a best-effort implementation for environments where Redis is
     * unavailable. It is not suitable for multi-instance deployments.
     *
     * @param key           the rate-limit key
     * @param maxRequests   the maximum allowed requests in the window
     * @param windowSeconds the window duration in seconds
     * @return a {@code Mono} emitting the evaluation result
     */
    private Mono<PolicyResult> evaluateInMemory(String key, int maxRequests, int windowSeconds) {
        return Mono.fromCallable(() -> {
            long now = System.currentTimeMillis();
            long windowMillis = windowSeconds * 1000L;

            Long windowStart = inMemoryWindowStarts.get(key);
            boolean newWindow = windowStart == null || (now - windowStart) >= windowMillis;

            AtomicLong counter;
            if (newWindow) {
                inMemoryWindowStarts.put(key, now);
                counter = new AtomicLong(1);
                inMemoryCounters.put(key, counter);
            } else {
                counter = inMemoryCounters.computeIfAbsent(key, k -> new AtomicLong(0));
                counter.incrementAndGet();
            }

            // Best-effort cleanup of expired entries to prevent memory leaks
            if (inMemoryWindowStarts.size() > 1000) {
                inMemoryWindowStarts.entrySet().removeIf(
                        entry -> (now - entry.getValue()) >= windowMillis);
                inMemoryCounters.keySet().retainAll(inMemoryWindowStarts.keySet());
            }

            return counter.get() <= maxRequests
                    ? PolicyResult.allowed()
                    : PolicyResult.denied("Rate limit exceeded");
        });
    }
}
