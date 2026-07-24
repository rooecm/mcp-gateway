package com.mcpgateway.transport;

import com.mcpgateway.session.RedisSharedSessionManager;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import io.modelcontextprotocol.util.Assert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;

/** Processes MCP Streamable HTTP requests independently of the SDK provider lifecycle. */
public class McpTransportRequestProcessor {

    private static final Logger logger = LoggerFactory.getLogger(McpTransportRequestProcessor.class);

    private final McpJsonMapper jsonMapper;
    private final RedisSharedSessionManager sessionManager;
    private final boolean disallowDelete;

    public McpTransportRequestProcessor(
            McpJsonMapper jsonMapper,
            RedisSharedSessionManager sessionManager,
            boolean disallowDelete) {
        Assert.notNull(jsonMapper, "JsonMapper must not be null");
        Assert.notNull(sessionManager, "SessionManager must not be null");
        this.jsonMapper = jsonMapper;
        this.sessionManager = sessionManager;
        this.disallowDelete = disallowDelete;
    }

    public Mono<McpPostResult> processPostRequest(
            String body, String sessionId, McpTransportContext transportContext) {
        if (sessionManager.isClosing()) {
            return withContext(Mono.just(new McpPostResult.Error(
                    HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down")), transportContext);
        }
        if (body == null || body.isBlank()) {
            return withContext(Mono.just(new McpPostResult.Error(
                    HttpStatus.BAD_REQUEST, "Empty request body")), transportContext);
        }

        Mono<McpPostResult> result = Mono.defer(() -> {
            try {
                McpSchema.JSONRPCMessage message = McpSchema.deserializeJsonRpcMessage(jsonMapper, body);

                if (message instanceof McpSchema.JSONRPCRequest request
                        && request.method().equals(McpSchema.METHOD_INITIALIZE)) {
                    TypeRef<McpSchema.InitializeRequest> typeReference = new TypeRef<>() {};
                    McpSchema.InitializeRequest initializeRequest =
                            jsonMapper.convertValue(request.params(), typeReference);

                    return sessionManager.initialize(initializeRequest)
                            .<McpPostResult>map(initialized -> new McpPostResult.InitializeSuccess(
                                    initialized.sessionId(), serializeInitializeResponse(request, initialized.result())));
                }

                if (sessionId == null || sessionId.isBlank()) {
                    return Mono.just(new McpPostResult.Error(HttpStatus.BAD_REQUEST, "Session ID missing"));
                }

                McpStreamableServerSession session = sessionManager.findSession(sessionId).orElse(null);
                if (session == null) {
                    return Mono.just(new McpPostResult.Error(
                            HttpStatus.NOT_FOUND, "Session not found: " + sessionId));
                }

                if (message instanceof McpSchema.JSONRPCResponse response) {
                    return session.accept(response).thenReturn(new McpPostResult.Accepted());
                }
                if (message instanceof McpSchema.JSONRPCNotification notification) {
                    return session.accept(notification).thenReturn(new McpPostResult.Accepted());
                }
                if (message instanceof McpSchema.JSONRPCRequest request) {
                    Flux<ServerSentEvent<?>> stream = Flux.<ServerSentEvent<?>>create(sink -> {
                        SseSessionTransport transport = new SseSessionTransport(jsonMapper, sink);
                        Disposable subscription = session.responseStream(request, transport)
                                .onErrorComplete(error -> {
                                    sink.error(error);
                                    return true;
                                })
                                .contextWrite(sink.contextView())
                                .subscribe();
                        sink.onCancel(subscription);
                    }).contextWrite(context -> context.put(McpTransportContext.KEY, transportContext));
                    return Mono.just(new McpPostResult.SseStream(stream));
                }

                return Mono.just(new McpPostResult.Error(HttpStatus.BAD_REQUEST, "Unknown message type"));
            }
            catch (IllegalArgumentException | IOException e) {
                logger.error("Failed to deserialize message: {}", e.getMessage());
                return Mono.just(new McpPostResult.Error(HttpStatus.BAD_REQUEST, "Invalid message format"));
            }
        });
        return withContext(result, transportContext);
    }

    public Mono<McpGetResult> processGetRequest(
            String sessionId, String lastEventId, McpTransportContext transportContext) {
        if (sessionManager.isClosing()) {
            return withContext(Mono.just(new McpGetResult.Error(
                    HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down")), transportContext);
        }
        if (sessionId == null || sessionId.isBlank()) {
            return withContext(Mono.just(new McpGetResult.Error(
                    HttpStatus.BAD_REQUEST, "Session ID missing")), transportContext);
        }

        McpStreamableServerSession session = sessionManager.findSession(sessionId).orElse(null);
        if (session == null) {
            return withContext(Mono.just(new McpGetResult.NotFound()), transportContext);
        }

        Flux<ServerSentEvent<?>> stream;
        if (lastEventId != null && !lastEventId.isBlank()) {
            stream = session.replay(lastEventId)
                    .map(message -> SseSessionTransport.toEvent(jsonMapper, message, null));
        }
        else {
            stream = Flux.create(sink -> {
                SseSessionTransport transport = new SseSessionTransport(jsonMapper, sink);
                McpStreamableServerSession.McpStreamableServerSessionStream listeningStream =
                        session.listeningStream(transport);
                sink.onDispose(listeningStream::close);
            });
        }

        Flux<ServerSentEvent<?>> contextualStream = stream
                .contextWrite(context -> context.put(McpTransportContext.KEY, transportContext));
        return withContext(Mono.just(new McpGetResult.SseStream(contextualStream)), transportContext);
    }

    public Mono<McpDeleteResult> processDeleteRequest(
            String sessionId, McpTransportContext transportContext) {
        if (sessionManager.isClosing()) {
            return withContext(Mono.just(new McpDeleteResult.Error(
                    HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down")), transportContext);
        }
        if (sessionId == null || sessionId.isBlank()) {
            return withContext(Mono.just(new McpDeleteResult.Error(
                    HttpStatus.BAD_REQUEST, "Session ID missing")), transportContext);
        }
        if (disallowDelete) {
            return withContext(Mono.just(new McpDeleteResult.MethodNotAllowed()), transportContext);
        }

        Mono<McpDeleteResult> result = sessionManager.deleteSession(sessionId)
                .map(deleted -> deleted
                        ? new McpDeleteResult.Ok()
                        : new McpDeleteResult.NotFound());
        return withContext(result, transportContext);
    }

    private String serializeInitializeResponse(
            McpSchema.JSONRPCRequest request, McpSchema.InitializeResult initializeResult) {
        McpSchema.JSONRPCResponse response = new McpSchema.JSONRPCResponse(
                McpSchema.JSONRPC_VERSION, request.id(), initializeResult, null);
        try {
            return jsonMapper.writeValueAsString(response);
        }
        catch (IOException e) {
            logger.warn("Failed to serialize initResponse", e);
            throw reactor.core.Exceptions.propagate(e);
        }
    }

    private <T> Mono<T> withContext(Mono<T> source, McpTransportContext transportContext) {
        return source.contextWrite(context -> context.put(McpTransportContext.KEY, transportContext));
    }
}
