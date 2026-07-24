package com.mcpgateway.common.port;

import com.mcpgateway.common.protocol.ToolCallHandler;
import com.mcpgateway.common.protocol.ToolDefinition;
import reactor.core.publisher.Mono;

/**
 * Infrastructure-facing port for managing tools on the MCP Server engine.
 * <p>
 * Distinct from {@link ToolRegistrationPort} (the cluster-aware business port):
 * this port exposes low-level add/remove/notify operations directly to the
 * server engine. Business code interacts with {@link ToolRegistrationPort};
 * {@code ToolServerPort} is consumed internally by the registration service
 * and implemented by the SDK adapter.
 * <p>
 * All methods are fully reactive and must never block.
 */
public interface ToolServerPort {

    /**
     * Adds (or replaces) a tool on the MCP Server.
     *
     * @param definition the domain-level tool definition
     * @param handler    the domain-level call handler
     * @return a {@link Mono} that completes when the tool has been added
     */
    Mono<Void> addTool(ToolDefinition definition, ToolCallHandler handler);

    /**
     * Removes a tool from the MCP Server by name.
     * Silently ignores non-existent tool names.
     *
     * @param toolName the name of the tool to remove
     * @return a {@link Mono} that completes when the tool has been removed
     */
    Mono<Void> removeTool(String toolName);

    /**
     * Notifies connected clients that the tool list has changed.
     *
     * @return a {@link Mono} that completes when the notification has been sent
     */
    Mono<Void> notifyToolsListChanged();
}
