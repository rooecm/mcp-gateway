package com.mcpgateway.transport;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerTransport;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.Exceptions;
import reactor.core.publisher.FluxSink;
import reactor.core.publisher.Mono;

import java.io.IOException;

/** Adapts an SSE sink to the MCP streamable session transport contract. */
final class SseSessionTransport implements McpStreamableServerTransport {

    static final String MESSAGE_EVENT_TYPE = "message";

    private final McpJsonMapper jsonMapper;
    private final FluxSink<ServerSentEvent<?>> sink;

    SseSessionTransport(McpJsonMapper jsonMapper, FluxSink<ServerSentEvent<?>> sink) {
        this.jsonMapper = jsonMapper;
        this.sink = sink;
    }

    static ServerSentEvent<?> toEvent(
            McpJsonMapper jsonMapper, McpSchema.JSONRPCMessage message, String messageId) {
        try {
            return ServerSentEvent.builder()
                    .id(messageId)
                    .event(MESSAGE_EVENT_TYPE)
                    .data(jsonMapper.writeValueAsString(message))
                    .build();
        }
        catch (IOException e) {
            throw Exceptions.propagate(e);
        }
    }

    @Override
    public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message) {
        return sendMessage(message, null);
    }

    @Override
    public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message, String messageId) {
        return Mono.fromSupplier(() -> toEvent(jsonMapper, message, messageId))
                .doOnNext(sink::next)
                .doOnError(error -> sink.error(Exceptions.unwrap(error)))
                .then();
    }

    @Override
    public <T> T unmarshalFrom(Object data, TypeRef<T> typeRef) {
        return jsonMapper.convertValue(data, typeRef);
    }

    @Override
    public Mono<Void> closeGracefully() {
        return Mono.fromRunnable(sink::complete);
    }

    @Override
    public void close() {
        sink.complete();
    }
}
