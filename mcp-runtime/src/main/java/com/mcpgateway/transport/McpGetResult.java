package com.mcpgateway.transport;

import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

/** Result of processing an MCP GET request. */
public sealed interface McpGetResult {

    record SseStream(Flux<ServerSentEvent<?>> stream) implements McpGetResult {}

    record NotFound() implements McpGetResult {}

    record Error(HttpStatus status, String message) implements McpGetResult {}
}
