package com.mcpgateway.mcp.tool;

import com.mcpgateway.entity.Tool;
import com.mcpgateway.gateway.model.ToolExecutionResult;
import com.mcpgateway.mcp.converter.ToolDefinitionBuilder;
import com.mcpgateway.repository.ToolRepository;
import com.mcpgateway.security.manager.ApiKeyReactiveAuthenticationManager;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Integrates database-registered tools with Spring AI's MCP Server by providing
 * a {@code List<McpServerFeatures.AsyncToolSpecification>} bean.
 * <p>
 * On application startup, all {@code ACTIVE} tools are loaded from the database.
 * For each tool, an {@link McpServerFeatures.AsyncToolSpecification} is built
 * consisting of:
 * <ul>
 *   <li>An {@link McpSchema.Tool} with the tool's name, description, and
 *       JSON Schema (built by {@link ToolDefinitionBuilder})</li>
 *   <li>A {@code callHandler} BiFunction that authenticates the API key from
 *       the transport context, delegates execution to
 *       {@link ToolExecutionHandler}, and maps the result to a
 *       {@link McpSchema.CallToolResult}</li>
 * </ul>
 * <p>
 * The {@code .block()} calls in the {@code @Bean} method are safe because they
 * execute once at startup. The handler itself is fully reactive and never blocks.
 */
@Configuration
public class DatabaseToolSpecificationProvider {

    private static final Logger log = LoggerFactory.getLogger(DatabaseToolSpecificationProvider.class);

    /**
     * Builds the list of MCP tool specifications from database-registered tools.
     *
     * @param toolRepository        the reactive tool repository
     * @param toolDefinitionBuilder builds JSON Schemas from parameter mappings
     * @param toolExecutionHandler  the central execution dispatcher
     * @param authManager           the API-key authentication manager
     * @return a list of async tool specifications (empty if no active tools)
     */
    @Bean
    @DependsOn("flywayInitializer")
    public List<McpServerFeatures.AsyncToolSpecification> mcpToolSpecifications(
            ToolRepository toolRepository,
            ToolDefinitionBuilder toolDefinitionBuilder,
            ToolExecutionHandler toolExecutionHandler,
            ApiKeyReactiveAuthenticationManager authManager) {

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

        // 2. Build a specification for each tool
        return tools.stream()
                .map(tool -> buildSpecification(
                        tool, toolDefinitionBuilder, toolExecutionHandler, authManager))
                .toList();
    }

    /**
     * Builds a single {@link McpServerFeatures.AsyncToolSpecification} for the
     * given tool.
     *
     * @param tool                  the tool entity
     * @param toolDefinitionBuilder the schema builder
     * @param executor              the execution dispatcher
     * @param authManager           the auth manager
     * @return the async tool specification
     */
    private McpServerFeatures.AsyncToolSpecification buildSpecification(
            Tool tool,
            ToolDefinitionBuilder toolDefinitionBuilder,
            ToolExecutionHandler executor,
            ApiKeyReactiveAuthenticationManager authManager) {

        // Build JSON Schema string (block — startup only)
        String inputSchemaJson;
        try {
            inputSchemaJson = toolDefinitionBuilder.buildJsonSchema(tool.getId()).block();
        } catch (Exception e) {
            log.warn("Failed to build JSON schema for tool '{}': {}", tool.getName(), e.getMessage());
            inputSchemaJson = "{\"type\":\"object\",\"properties\":{}}";
        }
        if (inputSchemaJson == null) {
            inputSchemaJson = "{\"type\":\"object\",\"properties\":{}}";
        }

        // Build McpSchema.Tool using the SDK's Tool builder
        McpJsonMapper jsonMapper = McpJsonMapper.getDefault();
        McpSchema.Tool mcpTool = McpSchema.Tool.builder()
                .name(tool.getName())
                .description(tool.getDescription())
                .inputSchema(jsonMapper, inputSchemaJson)
                .build();

        // Build the call handler (runtime — fully reactive, never blocks)
        BiFunction<McpAsyncServerExchange, McpSchema.CallToolRequest, Mono<McpSchema.CallToolResult>> handler =
                (exchange, request) -> {
                    // Extract API key from transport context
                    String apiKey = null;
                    try {
                        Object apiKeyObj = exchange.transportContext().get("apiKey");
                        if (apiKeyObj instanceof String s) {
                            apiKey = s;
                        }
                    } catch (Exception e) {
                        log.debug("Failed to extract apiKey from transport context: {}", e.getMessage());
                    }

                    if (apiKey == null || apiKey.isBlank()) {
                        return Mono.just(new McpSchema.CallToolResult(
                                "Missing or invalid API key", true));
                    }

                    // Extract arguments from the MCP request
                    Map<String, Object> rawArguments = request.arguments();
                    final Map<String, Object> arguments = rawArguments != null ? rawArguments : Map.of();

                    // Authenticate → Authorize → Execute → Map result
                    return authManager.authenticate(apiKey)
                            .flatMap(securityContext ->
                                    executor.execute(tool, arguments, securityContext))
                            .map(this::toCallToolResult)
                            .onErrorResume(e -> {
                                log.error("Tool execution error for '{}': {}", tool.getName(), e.getMessage(), e);
                                return Mono.just(new McpSchema.CallToolResult(
                                        "Internal error: " + e.getMessage(), true));
                            });
                };

        log.info("Registered MCP tool '{}' (protocol={}, id={})",
                tool.getName(), tool.getProtocol(), tool.getId());

        return McpServerFeatures.AsyncToolSpecification.builder()
                .tool(mcpTool)
                .callHandler(handler)
                .build();
    }

    /**
     * Maps a {@link ToolExecutionResult} to an MCP {@link McpSchema.CallToolResult}.
     *
     * @param result the execution result
     * @return the MCP call result
     */
    private McpSchema.CallToolResult toCallToolResult(ToolExecutionResult result) {
        if (result.isSuccess()) {
            String data = result.getData() != null ? result.getData() : "{}";
            return new McpSchema.CallToolResult(data, false);
        } else {
            String error = result.getError() != null ? result.getError() : "Unknown error";
            return new McpSchema.CallToolResult(error, true);
        }
    }
}
