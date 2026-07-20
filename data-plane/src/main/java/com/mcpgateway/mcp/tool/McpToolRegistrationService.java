package com.mcpgateway.mcp.tool;

import com.mcpgateway.cluster.ClusterToolSyncPublisher;
import com.mcpgateway.common.port.ToolRegistrationPort;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.gateway.model.ToolExecutionResult;
import com.mcpgateway.mcp.converter.ToolDefinitionBuilder;
import com.mcpgateway.repository.ToolRepository;
import com.mcpgateway.security.context.ApiKeySecurityContext;
import com.mcpgateway.security.manager.ApiKeyReactiveAuthenticationManager;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.server.McpAsyncServer;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.function.BiFunction;

/**
 * Dynamically registers and unregisters tools on the MCP Server at runtime.
 * <p>
 * Unlike {@link DatabaseToolSpecificationProvider}, which loads all ACTIVE tools
 * once at startup, this service allows the management layer
 * ({@link com.mcpgateway.management.service.ToolManagementService}) to keep the
 * MCP Server's tool list in sync with database changes in real time.
 * <p>
 * All methods are fully reactive and never block. Registration failures are
 * caught and logged so that database operations are never rolled back due to
 * an MCP registration issue.
 */
@Service
public class McpToolRegistrationService implements ToolRegistrationPort {

    private static final Logger log = LoggerFactory.getLogger(McpToolRegistrationService.class);

    private static final String FALLBACK_SCHEMA = "{\"type\":\"object\",\"properties\":{}}";

    private final McpAsyncServer mcpAsyncServer;
    private final ToolDefinitionBuilder toolDefinitionBuilder;
    private final ToolExecutionHandler toolExecutionHandler;
    private final ApiKeyReactiveAuthenticationManager authManager;
    private final ToolRepository toolRepository;
    private final ClusterToolSyncPublisher clusterPublisher;

    /**
     * Constructs the registration service.
     *
     * @param mcpAsyncServer         the MCP async server (lazily injected to avoid
     *                               circular dependency with the tool-spec bean)
     * @param toolDefinitionBuilder  builds JSON Schemas from parameter mappings
     * @param toolExecutionHandler   the central execution dispatcher
     * @param authManager            the API-key authentication manager
     * @param toolRepository         the reactive tool repository
     */
    public McpToolRegistrationService(
            @Lazy McpAsyncServer mcpAsyncServer,
            ToolDefinitionBuilder toolDefinitionBuilder,
            ToolExecutionHandler toolExecutionHandler,
            ApiKeyReactiveAuthenticationManager authManager,
            ToolRepository toolRepository,
            ClusterToolSyncPublisher clusterPublisher) {
        this.mcpAsyncServer = mcpAsyncServer;
        this.toolDefinitionBuilder = toolDefinitionBuilder;
        this.toolExecutionHandler = toolExecutionHandler;
        this.authManager = authManager;
        this.toolRepository = toolRepository;
        this.clusterPublisher = clusterPublisher;
    }

    /**
     * Registers a single tool on the MCP Server and notifies connected clients
     * that the tool list has changed.
     * <p>
     * The method is fully reactive: the JSON schema is built asynchronously and
     * the specification is assembled inside a {@code flatMap} without blocking.
     * Any error during registration is caught and logged so that callers can
     * safely chain this operation after a database save.
     *
     * @param tool the tool entity to register (must have a valid id for schema lookup)
     * @return a {@link Mono} that completes when registration and notification are done;
     *         errors are swallowed and logged
     */
    public Mono<Void> registerToolLocally(Tool tool) {
        return toolDefinitionBuilder.buildJsonSchema(tool.getId())
                .defaultIfEmpty(FALLBACK_SCHEMA)
                .onErrorResume(e -> {
                    log.warn("Failed to build JSON schema for tool '{}': {}",
                            tool.getName(), e.getMessage());
                    return Mono.just(FALLBACK_SCHEMA);
                })
                .flatMap(schemaJson -> {
                    McpSchema.Tool mcpTool = buildMcpTool(tool, schemaJson);
                    BiFunction<McpAsyncServerExchange, McpSchema.CallToolRequest, Mono<McpSchema.CallToolResult>> handler =
                            buildCallHandler(tool);

                    McpServerFeatures.AsyncToolSpecification spec =
                            McpServerFeatures.AsyncToolSpecification.builder()
                                    .tool(mcpTool)
                                    .callHandler(handler)
                                    .build();

                    return mcpAsyncServer.addTool(spec)
                            .then(mcpAsyncServer.notifyToolsListChanged());
                })
                .doOnSuccess(v -> log.info(
                        "Dynamically registered MCP tool '{}' (protocol={}, id={})",
                        tool.getName(), tool.getProtocol(), tool.getId()))
                .onErrorResume(e -> {
                    log.error("Failed to dynamically register tool '{}': {}",
                            tool.getName(), e.getMessage(), e);
                    return Mono.empty();
                });
    }

    /**
     * Removes a tool from the MCP Server and notifies connected clients.
     * <p>
     * {@code McpAsyncServer.removeTool} silently ignores non-existent tool names,
     * so this method is safe to call even if the tool was never registered.
     *
     * @param toolName the name of the tool to remove
     * @return a {@link Mono} that completes when removal and notification are done;
     *         errors are swallowed and logged
     */
    public Mono<Void> unregisterToolLocally(String toolName) {
        return mcpAsyncServer.removeTool(toolName)
                .then(mcpAsyncServer.notifyToolsListChanged())
                .doOnSuccess(v -> log.info(
                        "Dynamically unregistered MCP tool '{}'", toolName))
                .onErrorResume(e -> {
                    log.error("Failed to dynamically unregister tool '{}': {}",
                            toolName, e.getMessage(), e);
                    return Mono.empty();
                });
    }

    /**
     * Atomically updates a tool's registration by first removing the old tool
     * (by its previous name) and then registering the updated tool.
     * <p>
     * If the tool name has not changed, the old name and new name are the same;
     * the removal is still safe (silently ignored if not registered) and the
     * new registration follows immediately.
     *
     * @param tool        the updated tool entity
     * @param oldToolName the tool's previous name (may equal {@code tool.getName()})
     * @return a {@link Mono} that completes when re-registration is done;
     *         errors are swallowed and logged
     */
    public Mono<Void> reregisterToolLocally(Tool tool, String oldToolName) {
        return unregisterToolLocally(oldToolName)
                .then(registerToolLocally(tool));
    }

    // ------------------------------------------------------------------
    //  Cluster-aware methods (local operation + Redis Pub/Sub notification)
    // ------------------------------------------------------------------

    /**
     * Registers a tool locally and publishes a REGISTER notification to
     * other nodes via Redis Pub/Sub.
     * <p>
     * This is the method called by {@link com.mcpgateway.management.service.ToolManagementService}
     * after persisting a new tool.
     *
     * @param tool the tool entity to register
     * @return a {@link Mono} that completes when local registration and
     *         Redis notification are done
     */
    public Mono<Void> registerTool(Tool tool) {
        return registerToolLocally(tool)
                .then(clusterPublisher.publishRegister(tool.getId()));
    }

    /**
     * Removes a tool locally and publishes an UNREGISTER notification to
     * other nodes via Redis Pub/Sub.
     *
     * @param toolName the name of the tool to remove
     * @return a {@link Mono} that completes when local removal and
     *         Redis notification are done
     */
    public Mono<Void> unregisterTool(String toolName) {
        return unregisterToolLocally(toolName)
                .then(clusterPublisher.publishUnregister(toolName));
    }

    /**
     * Re-registers a tool locally and publishes a REREGISTER notification
     * to other nodes via Redis Pub/Sub.
     *
     * @param tool        the updated tool entity
     * @param oldToolName the tool's previous name
     * @return a {@link Mono} that completes when local re-registration and
     *         Redis notification are done
     */
    public Mono<Void> reregisterTool(Tool tool, String oldToolName) {
        return reregisterToolLocally(tool, oldToolName)
                .then(clusterPublisher.publishReregister(tool.getId(), oldToolName));
    }

    // ------------------------------------------------------------------
    //  Internal helpers
    // ------------------------------------------------------------------

    /**
     * Builds an {@link McpSchema.Tool} from the entity and a pre-built JSON
     * schema string.
     *
     * @param tool       the tool entity
     * @param schemaJson the JSON Schema string for input parameters
     * @return the MCP schema tool
     */
    private McpSchema.Tool buildMcpTool(Tool tool, String schemaJson) {
        McpJsonMapper jsonMapper = McpJsonMapper.getDefault();
        return McpSchema.Tool.builder()
                .name(tool.getName())
                .description(tool.getDescription())
                .inputSchema(jsonMapper, schemaJson)
                .build();
    }

    /**
     * Builds the call handler BiFunction for a tool.
     * <p>
     * The handler extracts the API key from the transport context, authenticates
     * via {@link ApiKeyReactiveAuthenticationManager}, delegates execution to
     * {@link ToolExecutionHandler}, and maps the result to an
     * {@link McpSchema.CallToolResult}.
     *
     * @param tool the tool entity captured by the handler closure
     * @return the call handler
     */
    private BiFunction<McpAsyncServerExchange, McpSchema.CallToolRequest, Mono<McpSchema.CallToolResult>> buildCallHandler(
            Tool tool) {
        return (exchange, request) -> {
            // --- 1. Extract API key from transport context ---
            String apiKey = null;
            try {
                Object apiKeyObj = exchange.transportContext().get("apiKey");
                if (apiKeyObj instanceof String s) {
                    apiKey = s;
                }
            } catch (Exception e) {
                log.debug("Failed to extract apiKey from transport context: {}",
                        e.getMessage());
            }

            if (apiKey == null || apiKey.isBlank()) {
                return Mono.just(new McpSchema.CallToolResult(
                        "Missing or invalid API key", true));
            }

            // --- 2. Extract arguments ---
            Map<String, Object> rawArguments = request.arguments();
            final Map<String, Object> arguments =
                    rawArguments != null ? rawArguments : Map.of();

            // --- 3. Authenticate → Execute → Map result ---
            return authManager.authenticate(apiKey)
                    .flatMap(securityContext ->
                            toolExecutionHandler.execute(tool, arguments, securityContext))
                    .map(this::toCallToolResult)
                    .onErrorResume(e -> {
                        log.error("Tool execution error for '{}': {}",
                                tool.getName(), e.getMessage(), e);
                        return Mono.just(new McpSchema.CallToolResult(
                                "Internal error: " + e.getMessage(), true));
                    });
        };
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
