package com.mcpgateway.common.protocol;

/**
 * Domain-level tool invocation result, decoupled from the MCP SDK.
 * <p>
 * Carries the response content and an error flag. Adapters convert this to
 * the SDK's {@code McpSchema.CallToolResult} via field-level mapping.
 *
 * @param content  the response payload (JSON string on success, error message on failure)
 * @param isError  {@code true} if this represents an error result
 */
public record ToolCallResult(String content, boolean isError) {

    /**
     * Factory for a successful result.
     *
     * @param content the response payload
     * @return a success result
     */
    public static ToolCallResult success(String content) {
        return new ToolCallResult(content != null ? content : "{}", false);
    }

    /**
     * Factory for an error result.
     *
     * @param content the error message
     * @return an error result
     */
    public static ToolCallResult error(String content) {
        return new ToolCallResult(content != null ? content : "Unknown error", true);
    }
}
