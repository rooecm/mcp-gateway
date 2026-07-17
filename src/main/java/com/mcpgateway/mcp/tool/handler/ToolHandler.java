package com.mcpgateway.mcp.tool.handler;

import com.mcpgateway.entity.Tool;
import com.mcpgateway.gateway.model.ToolExecutionResult;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Strategy interface for executing tools of a specific protocol.
 * <p>
 * Each implementation handles a single protocol (e.g. {@code "HTTP"} or
 * {@code "MCP_NATIVE"}) and is registered in the
 * {@link com.mcpgateway.mcp.tool.ToolExecutionHandler} dispatch map by its
 * {@link #getProtocol()} value.
 */
public interface ToolHandler {

    /**
     * Returns the protocol this handler supports.
     *
     * @return {@code "HTTP"} or {@code "MCP_NATIVE"}
     */
    String getProtocol();

    /**
     * Executes the given tool with the supplied arguments.
     *
     * @param tool      the tool entity containing configuration metadata
     * @param arguments the MCP input arguments keyed by parameter name
     * @return a {@link Mono} emitting the execution result
     */
    Mono<ToolExecutionResult> execute(Tool tool, Map<String, Object> arguments);
}
