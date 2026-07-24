package com.mcpgateway.transport;

import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

/** Result of processing an MCP POST request. */
public sealed interface McpPostResult {

    record InitializeSuccess(String sessionId, String jsonBody) implements McpPostResult {}

    record Accepted() implements McpPostResult {}

    record SseStream(Flux<ServerSentEvent<?>> stream) implements McpPostResult {}

    record Error(HttpStatus status, String message) implements McpPostResult {}
}
