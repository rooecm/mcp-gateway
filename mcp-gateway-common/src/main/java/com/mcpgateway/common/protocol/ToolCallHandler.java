package com.mcpgateway.common.protocol;

import reactor.core.publisher.Mono;

/**
 * Functional interface for handling a tool invocation, decoupled from the MCP SDK.
 * <p>
 * Defined as a top-level interface in {@code mcp-common} (rather than nested
 * inside {@code ToolServerPort}) to keep the dependency direction clean:
 * {@code mcp-storage} depends on {@code mcp-common}, so both the port and its
 * handler parameter type can reference this interface without circular
 * dependencies.
 */
@FunctionalInterface
public interface ToolCallHandler {

    /**
     * Handles a tool invocation request.
     *
     * @param request the domain-level call request
     * @return a {@link Mono} emitting the call result
     */
    Mono<ToolCallResult> handle(ToolCallRequest request);
}
