package com.mcpgateway.tool.adapter;

import com.mcpgateway.common.port.ToolServerPort;
import com.mcpgateway.common.protocol.ToolCallHandler;
import com.mcpgateway.common.protocol.ToolCallRequest;
import com.mcpgateway.common.protocol.ToolCallResult;
import com.mcpgateway.common.protocol.ToolDefinition;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.server.McpAsyncServer;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.function.BiFunction;

/**
 * SDK adapter implementing {@link ToolServerPort}.
 * <p>
 * Bridges the domain-level tool management API to the MCP SDK's
 * {@link McpAsyncServer}. All SDK type construction is isolated here so that
 * business code never imports {@code io.modelcontextprotocol}.
 * <p>
 * The {@code @Lazy} circular-dependency guard is applied at the injection point
 * in {@link SdkToolServerConfig} (matching the original code's L62 behavior).
 */
public class SdkToolServerAdapter implements ToolServerPort {

    private static final Logger log = LoggerFactory.getLogger(SdkToolServerAdapter.class);

    private final McpAsyncServer mcpAsyncServer;

    /**
     * Constructs the adapter.
     *
     * @param mcpAsyncServer the MCP async server (injected with {@code @Lazy}
     *                       in {@link SdkToolServerConfig})
     */
    public SdkToolServerAdapter(McpAsyncServer mcpAsyncServer) {
        this.mcpAsyncServer = mcpAsyncServer;
    }

    @Override
    public Mono<Void> addTool(ToolDefinition definition, ToolCallHandler handler) {
        McpServerFeatures.AsyncToolSpecification spec =
                toAsyncToolSpecification(definition, handler);
        return mcpAsyncServer.addTool(spec);
    }

    @Override
    public Mono<Void> removeTool(String toolName) {
        return mcpAsyncServer.removeTool(toolName);
    }

    @Override
    public Mono<Void> notifyToolsListChanged() {
        return mcpAsyncServer.notifyToolsListChanged();
    }

    // ------------------------------------------------------------------
    //  Static mapping methods — shared with SdkToolSpecificationConverter
    // ------------------------------------------------------------------

    /**
     * Converts a domain {@link ToolDefinition} + {@link ToolCallHandler} into
     * an SDK {@link McpServerFeatures.AsyncToolSpecification}.
     * <p>
     * This is the single point where SDK tool specifications are constructed,
     * used by both the runtime adapter and the startup converter.
     *
     * @param definition the domain tool definition
     * @param handler    the domain call handler
     * @return the SDK async tool specification
     */
    static McpServerFeatures.AsyncToolSpecification toAsyncToolSpecification(
            ToolDefinition definition, ToolCallHandler handler) {
        McpSchema.Tool mcpTool = toMcpTool(definition);
        BiFunction<McpAsyncServerExchange, McpSchema.CallToolRequest, Mono<McpSchema.CallToolResult>> sdkHandler =
                toSdkHandler(definition.name(), handler);
        return McpServerFeatures.AsyncToolSpecification.builder()
                .tool(mcpTool)
                .callHandler(sdkHandler)
                .build();
    }

    /**
     * Maps a domain {@link ToolDefinition} to an SDK {@link McpSchema.Tool}
     * via field-level construction (zero-copy, no JSON round-trip).
     *
     * @param def the domain tool definition
     * @return the MCP schema tool
     */
    static McpSchema.Tool toMcpTool(ToolDefinition def) {
        McpJsonMapper jsonMapper = McpJsonMapper.getDefault();
        return McpSchema.Tool.builder()
                .name(def.name())
                .description(def.description())
                .inputSchema(jsonMapper, def.inputSchemaJson())
                .build();
    }

    /**
     * Wraps a domain {@link ToolCallHandler} into an SDK call-handler BiFunction.
     * <p>
     * The wrapper extracts the API key from the transport context (1:1 copy of
     * the original {@code buildCallHandler} L242-253 logic), builds a
     * {@link ToolCallRequest}, delegates to the domain handler, and maps the
     * {@link ToolCallResult} back to {@link McpSchema.CallToolResult}.
     *
     * @param toolName the tool name (captured in the closure)
     * @param handler  the domain call handler
     * @return the SDK BiFunction call handler
     */
    static BiFunction<McpAsyncServerExchange, McpSchema.CallToolRequest, Mono<McpSchema.CallToolResult>> toSdkHandler(
            String toolName, ToolCallHandler handler) {
        return (exchange, request) -> {
            // --- 1. Extract API key from transport context ---
            String apiKey = extractApiKey(exchange);

            // --- 2. Extract arguments ---
            Map<String, Object> rawArguments = request.arguments();
            final Map<String, Object> arguments =
                    rawArguments != null ? rawArguments : Map.of();

            // --- 3. Delegate to domain handler and map result ---
            return handler.handle(new ToolCallRequest(toolName, arguments, apiKey))
                    .map(r -> new McpSchema.CallToolResult(r.content(), r.isError()));
        };
    }

    /**
     * Extracts the API key from the MCP exchange's transport context.
     * <p>
     * 1:1 copy of the original extraction logic from
     * {@code McpToolRegistrationService.buildCallHandler} (L242-253) and
     * {@code DatabaseToolSpecificationProvider} (L127-135).
     *
     * @param exchange the MCP async server exchange
     * @return the API key string, or {@code null} if not found
     */
    private static String extractApiKey(McpAsyncServerExchange exchange) {
        try {
            Object apiKeyObj = exchange.transportContext().get("apiKey");
            if (apiKeyObj instanceof String s) {
                return s;
            }
        } catch (Exception e) {
            log.debug("Failed to extract apiKey from transport context: {}", e.getMessage());
        }
        return null;
    }
}
