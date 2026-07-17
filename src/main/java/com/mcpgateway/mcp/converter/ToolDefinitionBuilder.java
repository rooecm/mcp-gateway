package com.mcpgateway.mcp.converter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mcpgateway.entity.ToolParamMapping;
import com.mcpgateway.repository.ToolParamMappingRepository;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Builds a JSON Schema string from {@code mcp_tool_param_mappings} records
 * for a given tool.
 * <p>
 * The resulting schema follows the MCP input-schema format:
 * <pre>{@code
 * {
 *   "type": "object",
 *   "properties": {
 *     "paramName": {
 *       "type": "string",
 *       "description": "参数描述",
 *       "minLength": 1
 *     }
 *   },
 *   "required": ["requiredParam1"]
 * }
 * }</pre>
 */
@Component
public class ToolDefinitionBuilder {

    private final ToolParamMappingRepository paramMappingRepository;
    private final ObjectMapper objectMapper;

    public ToolDefinitionBuilder(ToolParamMappingRepository paramMappingRepository,
                                 ObjectMapper objectMapper) {
        this.paramMappingRepository = paramMappingRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Builds the JSON Schema (as a JSON string) describing the MCP input
     * parameters for the tool identified by {@code toolId}.
     *
     * @param toolId the database ID of the tool
     * @return a {@link Mono} emitting the JSON Schema string
     */
    public Mono<String> buildJsonSchema(Long toolId) {
        return paramMappingRepository.findByToolId(toolId)
                .collectList()
                .map(this::toSchema);
    }

    private String toSchema(List<ToolParamMapping> mappings) {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");

        ObjectNode properties = objectMapper.createObjectNode();
        ArrayNode required = objectMapper.createArrayNode();

        for (ToolParamMapping mapping : mappings) {
            ObjectNode property = objectMapper.createObjectNode();

            // type
            if (mapping.getParamType() != null) {
                property.put("type", mapping.getParamType());
            }

            // description
            if (mapping.getParamDescription() != null) {
                property.put("description", mapping.getParamDescription());
            }

            // constraints — JSON string parsed and merged field-by-field
            if (mapping.getParamConstraints() != null && !mapping.getParamConstraints().isBlank()) {
                try {
                    JsonNode constraints = objectMapper.readTree(mapping.getParamConstraints());
                    constraints.fields().forEachRemaining(entry ->
                            property.set(entry.getKey(), entry.getValue()));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(
                            "Failed to parse paramConstraints JSON for mapping id="
                                    + mapping.getId() + ", mcpParamName=" + mapping.getMcpParamName(), e);
                }
            }

            properties.set(mapping.getMcpParamName(), property);

            // required
            if (Boolean.TRUE.equals(mapping.getRequired())) {
                required.add(mapping.getMcpParamName());
            }
        }

        schema.set("properties", properties);
        schema.set("required", required);

        return schema.toString();
    }
}
