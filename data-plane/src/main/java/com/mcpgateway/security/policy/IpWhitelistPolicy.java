package com.mcpgateway.security.policy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.entity.SecurityPolicyEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * IP whitelist / blacklist policy.
 * <p>
 * <b>Config JSON (whitelist mode)</b>:
 * <pre>{@code {"mode": "whitelist", "ips": ["192.168.1.1", "10.0.0.0/8"]}}</pre>
 * In whitelist mode, only IPs listed in {@code ips} are allowed; all others are denied.
 * <p>
 * <b>Config JSON (blacklist mode)</b>:
 * <pre>{@code {"mode": "blacklist", "ips": ["1.2.3.4"]}}</pre>
 * In blacklist mode, IPs listed in {@code ips} are denied; all others are allowed.
 * <p>
 * CIDR notation (e.g. {@code 10.0.0.0/8}) is supported for IPv4. Entries without
 * a {@code /} prefix are treated as exact matches. When {@code requestIp} is
 * {@code null} or blank the request is allowed (cannot determine the source IP).
 *
 * @see SecurityPolicy
 */
@Component
public class IpWhitelistPolicy implements SecurityPolicy {

    /** Thread-safe JSON parser for reading the policy {@code config} field. */
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getType() {
        return "IP_WHITELIST";
    }

    @Override
    public Mono<PolicyResult> evaluate(PolicyEvaluationContext context, SecurityPolicyEntity policyEntity) {
        String requestIp = context.getRequestIp();
        if (requestIp == null || requestIp.isBlank()) {
            return Mono.just(PolicyResult.allowed());
        }

        String mode;
        List<String> ipEntries;
        try {
            JsonNode config = objectMapper.readTree(policyEntity.getConfig());
            mode = config.has("mode") ? config.get("mode").asText() : "whitelist";
            ipEntries = new ArrayList<>();
            if (config.has("ips") && config.get("ips").isArray()) {
                for (JsonNode ipNode : config.get("ips")) {
                    ipEntries.add(ipNode.asText());
                }
            }
        } catch (Exception e) {
            return Mono.just(PolicyResult.allowed());
        }

        boolean ipMatches = false;
        for (String entry : ipEntries) {
            if (matchesIp(requestIp, entry)) {
                ipMatches = true;
                break;
            }
        }

        if ("blacklist".equalsIgnoreCase(mode)) {
            return Mono.just(ipMatches
                    ? PolicyResult.denied("IP " + requestIp + " is blacklisted")
                    : PolicyResult.allowed());
        }
        // Default: whitelist mode
        return Mono.just(ipMatches
                ? PolicyResult.allowed()
                : PolicyResult.denied("IP " + requestIp + " is not in whitelist"));
    }

    /**
     * Checks whether the request IP matches an entry, supporting both exact
     * matches and CIDR notation.
     *
     * @param requestIp the IP to check
     * @param entry     an exact IP or CIDR range (e.g. {@code 10.0.0.0/8})
     * @return {@code true} if the IP matches the entry
     */
    private boolean matchesIp(String requestIp, String entry) {
        if (entry.contains("/")) {
            return matchesCidr(requestIp, entry);
        }
        return requestIp.equals(entry);
    }

    /**
     * Performs IPv4 CIDR matching by converting both the request IP and the
     * CIDR network address to 32-bit integers and applying a bitmask.
     *
     * @param ip   the request IP address
     * @param cidr the CIDR range (e.g. {@code 10.0.0.0/8})
     * @return {@code true} if the IP falls within the CIDR range
     */
    private boolean matchesCidr(String ip, String cidr) {
        try {
            String[] parts = cidr.split("/");
            String cidrIp = parts[0];
            int prefixLength = Integer.parseInt(parts[1]);

            long ipLong = ipToLong(ip);
            long cidrIpLong = ipToLong(cidrIp);

            long mask = prefixLength == 0 ? 0L : (-1L << (32 - prefixLength));

            return (ipLong & mask) == (cidrIpLong & mask);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Converts an IPv4 dotted-decimal string to a 32-bit unsigned long.
     *
     * @param ip the IPv4 address (e.g. {@code "192.168.1.1"})
     * @return the numeric representation
     */
    private long ipToLong(String ip) {
        String[] octets = ip.split("\\.");
        long result = 0;
        for (int i = 0; i < 4; i++) {
            result = result * 256 + Integer.parseInt(octets[i]);
        }
        return result;
    }
}
