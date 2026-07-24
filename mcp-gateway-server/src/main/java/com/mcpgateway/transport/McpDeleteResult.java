package com.mcpgateway.transport;

import org.springframework.http.HttpStatus;

/** Result of processing an MCP DELETE request. */
public sealed interface McpDeleteResult {

    record Ok() implements McpDeleteResult {}

    record NotFound() implements McpDeleteResult {}

    record MethodNotAllowed() implements McpDeleteResult {}

    record Error(HttpStatus status, String message) implements McpDeleteResult {}
}
