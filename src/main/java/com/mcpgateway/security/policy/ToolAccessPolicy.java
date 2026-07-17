package com.mcpgateway.security.policy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.entity.SecurityPolicyEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * Tool access control policy based on allow / deny lists.
 * <p>
 * <b>Config JSON</b>:
 * <pre>{@code
 * {
 *   "allowedTools": ["echo__httpbin_get"],
 *   "deniedTools": ["admin__delete_all"]
 * }
 * }</pre>
 * <p>
 * Evaluation rules (checked in order):
 * <ol>
 *     <li>If {@code deniedTools} contains the current tool name → <b>deny</b></li>
 *     <li>If {@code allowedTools} is non-empty and does not contain the tool name → <b>deny</b></li>
 *     <li>Otherwise → <b>allow</b></li>
 * </ol>
 * When {@code allowedTools} is empty or absent, all tools not explicitly denied are allowed.
 *
 * @see SecurityPolicy
 */
@Component
public class ToolAccessPolicy implements SecurityPolicy {

    /** Thread-safe JSON parser for reading the policy {@code config} field. */
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getType() {
        return "TOOL_ACCESS";
    }

    @Override
    public Mono<PolicyResult> evaluate(PolicyEvaluationContext context, SecurityPolicyEntity policyEntity) {
        String toolName = context.getToolName();
        if (toolName == null || toolName.isBlank()) {
            return Mono.just(PolicyResult.allowed());
        }

        List<String> deniedTools;
        List<String> allowedTools;
        try {
            JsonNode config = objectMapper.readTree(policyEntity.getConfig());
            deniedTools = parseStringList(config, "deniedTools");
            allowedTools = parseStringList(config, "allowedTools");
        } catch (Exception e) {
            return Mono.just(PolicyResult.allowed());
        }

        // Rule 1: explicitly denied tools
        if (deniedTools.contains(toolName)) {
            return Mono.just(PolicyResult.denied(
                    "Tool '" + toolName + "' is denied by policy"));
        }

        // Rule 2: if allowedTools is non-empty, the tool must be in it
        if (!allowedTools.isEmpty() && !allowedTools.contains(toolName)) {
            return Mono.just(PolicyResult.denied(
                    "Tool '" + toolName + "' is not in allowed tools list"));
        }

        // Rule 3: allow
        return Mono.just(PolicyResult.allowed());
    }

    /**
     * Extracts a string array field from the JSON config node.
     *
     * @param config    the JSON config root
     * @param fieldName the array field to extract
     * @return a list of strings (empty if the field is absent or not an array)
     */
    private List<String> parseStringList(JsonNode config, String fieldName) {
        List<String> result = new ArrayList<>();
        if (config.has(fieldName) && config.get(fieldName).isArray()) {
            for (JsonNode node : config.get(fieldName)) {
                result.add(node.asText());
            }
        }
        return result;
    }
}
