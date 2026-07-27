package com.mcpgateway.tool;

import com.mcpgateway.common.protocol.ToolCallHandler;
import com.mcpgateway.common.protocol.ToolDefinition;
import com.mcpgateway.common.protocol.ToolRegistration;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolCollectionMapping;
import com.mcpgateway.repository.ToolCollectionMappingRepository;
import com.mcpgateway.repository.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Integrates database-registered tools with the tool server by providing a
 * {@code List<ToolRegistration>} bean.
 * <p>
 * On application startup, all {@code ACTIVE} tools are loaded from the database.
 * For each tool, a {@link ToolRegistration} is built consisting of:
 * <ul>
 *   <li>A {@link ToolDefinition} with the tool's name, description, and
 *       JSON Schema (built by {@link ToolDefinitionBuilder})</li>
 *   <li>A {@link ToolCallHandler} created by {@link ToolCallHandlerFactory}
 *       that authenticates the API key, delegates execution to
 *       {@link ToolExecutionHandler}, and maps the result</li>
 * </ul>
 * <p>
 * The {@code .block()} calls in the {@code @Bean} method are safe because they
 * execute once at startup. The handler itself is fully reactive and never blocks.
 * <p>
 * SDK decoupling: this class no longer imports {@code io.modelcontextprotocol}.
 * SDK type construction is handled by {@code SdkToolSpecificationConverter} in
 * the adapter sub-package.
 */
@Configuration
public class DatabaseToolSpecificationProvider {

    private static final Logger log = LoggerFactory.getLogger(DatabaseToolSpecificationProvider.class);

    private static final String FALLBACK_SCHEMA = "{\"type\":\"object\",\"properties\":{}}";

    /**
     * Builds the list of domain tool registrations from database-registered tools.
     *
     * @param toolRepository        the reactive tool repository
     * @param toolDefinitionBuilder builds JSON Schemas from parameter mappings
     * @param handlerFactory        creates domain-level call handlers
     * @param mappingRepository     the tool-collection mapping repository (many-to-many)
     * @return a list of tool registrations (empty if no active tools)
     */
    @Bean
    @DependsOn("flywayInitializer")
    public List<ToolRegistration> mcpToolSpecifications(
            ToolRepository toolRepository,
            ToolDefinitionBuilder toolDefinitionBuilder,
            ToolCallHandlerFactory handlerFactory,
            ToolCollectionMappingRepository mappingRepository) {

        // 1. Load all ACTIVE tools from the database (block — startup only)
        List<Tool> tools;
        try {
            tools = toolRepository.findByStatus("ACTIVE").collectList().block();
        } catch (Exception e) {
            log.error("Failed to load active tools from database: {}", e.getMessage(), e);
            return List.of();
        }

        if (tools == null || tools.isEmpty()) {
            log.info("No active tools found in database — registering empty tool list");
            return List.of();
        }

        log.info("Loading {} active tool(s) from database", tools.size());

        // 2. Batch-load all tool-collection mappings (single query) and group by toolId
        Map<Long, Set<Long>> toolCollectionMapTemp;
        try {
            toolCollectionMapTemp = mappingRepository.findAll()
                    .collectList().block().stream()
                    .collect(Collectors.groupingBy(
                            ToolCollectionMapping::getToolId,
                            Collectors.mapping(
                                    ToolCollectionMapping::getCollectionId,
                                    Collectors.toSet())));
        } catch (Exception e) {
            log.warn("Failed to load tool-collection mappings: {}", e.getMessage(), e);
            toolCollectionMapTemp = Map.of();
        }
        final Map<Long, Set<Long>> toolCollectionMap = toolCollectionMapTemp;

        // 3. Populate the transient collectionIds field on each Tool entity
        tools.forEach(tool -> tool.setCollectionIds(
                toolCollectionMap.getOrDefault(tool.getId(), Set.of())));

        // 4. Build a registration for each tool
        return tools.stream()
                .map(tool -> buildRegistration(tool, toolDefinitionBuilder, handlerFactory))
                .toList();
    }

    /**
     * Builds a single {@link ToolRegistration} for the given tool.
     *
     * @param tool                  the tool entity
     * @param toolDefinitionBuilder the schema builder
     * @param handlerFactory        the call handler factory
     * @return the tool registration
     */
    private ToolRegistration buildRegistration(
            Tool tool,
            ToolDefinitionBuilder toolDefinitionBuilder,
            ToolCallHandlerFactory handlerFactory) {

        // Build JSON Schema string (block — startup only)
        String inputSchemaJson;
        try {
            inputSchemaJson = toolDefinitionBuilder.buildJsonSchema(tool.getId()).block();
        } catch (Exception e) {
            log.warn("Failed to build JSON schema for tool '{}': {}", tool.getName(), e.getMessage());
            inputSchemaJson = FALLBACK_SCHEMA;
        }
        if (inputSchemaJson == null) {
            inputSchemaJson = FALLBACK_SCHEMA;
        }

        // Build domain ToolDefinition (field-level mapping, no SDK types)
        ToolDefinition definition = new ToolDefinition(
                tool.getName(), tool.getDescription(), inputSchemaJson);

        // Create the call handler via the shared factory
        ToolCallHandler handler = handlerFactory.create(tool);

        log.info("Registered MCP tool '{}' (protocol={}, id={})",
                tool.getName(), tool.getProtocol(), tool.getId());

        return new ToolRegistration(definition, handler);
    }
}
