package com.mcpgateway.gateway.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Immutable result of a tool execution.
 * <p>
 * Carries either the successful response data (as a JSON string) or an error
 * message, along with the execution duration in milliseconds.
 *
 * @param success    whether the execution completed successfully
 * @param data       the response payload as a JSON string (when {@code success} is {@code true})
 * @param error      the error message (when {@code success} is {@code false})
 * @param durationMs the execution duration in milliseconds
 */
@Getter
@AllArgsConstructor
public class ToolExecutionResult {

    private final boolean success;
    private final String data;
    private final String error;
    private final long durationMs;

    /**
     * Factory for a successful execution.
     *
     * @param data       the response payload as a JSON string
     * @param durationMs the execution duration in milliseconds
     * @return a success result
     */
    public static ToolExecutionResult success(String data, long durationMs) {
        return new ToolExecutionResult(true, data, null, durationMs);
    }

    /**
     * Factory for a failed execution.
     *
     * @param error      the error message
     * @param durationMs the execution duration in milliseconds
     * @return a failure result
     */
    public static ToolExecutionResult failed(String error, long durationMs) {
        return new ToolExecutionResult(false, null, error, durationMs);
    }
}
