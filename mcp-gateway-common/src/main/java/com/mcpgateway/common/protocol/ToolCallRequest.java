package com.mcpgateway.common.protocol;

import java.util.Map;

/**
 * Domain-level tool invocation request, decoupled from the MCP SDK.
 * <p>
 * Carries the tool name, input arguments, and the API key extracted from the
 * transport context. Adapters populate this from SDK exchange objects so that
 * business handlers never touch SDK types.
 *
 * @param toolName  the name of the tool to invoke
 * @param arguments the input arguments (never {@code null}; empty map if none)
 * @param apiKey    the raw API key for authentication (may be {@code null})
 */
public record ToolCallRequest(String toolName, Map<String, Object> arguments, String apiKey) {}
