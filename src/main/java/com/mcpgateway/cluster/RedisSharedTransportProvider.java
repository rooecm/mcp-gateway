package com.mcpgateway.cluster;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.spec.HttpHeaders;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import io.modelcontextprotocol.spec.McpStreamableServerTransport;
import io.modelcontextprotocol.spec.McpStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.ProtocolVersions;
import io.modelcontextprotocol.util.Assert;
import io.modelcontextprotocol.util.KeepAliveScheduler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.Disposable;
import reactor.core.Exceptions;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Custom implementation of {@link McpStreamableServerTransportProvider} that
 * integrates with Redis for cross-node session metadata sharing.
 * <p>
 * This implementation closely mirrors the SDK's
 * {@code WebFluxStreamableServerTransportProvider} but adds
 * {@link RedisSessionRegistry} integration: when a session is created
 * (initialize request), its metadata is registered in Redis; when a session
 * is deleted or the server shuts down, the Redis entry is removed.
 * <p>
 * The session <em>instance</em> always remains node-local because SSE streams
 * cannot be proxied across nodes. Only lightweight metadata (sessionId,
 * nodeId, createdAt) is replicated to Redis for monitoring and discovery.
 * <p>
 * <b>No reflection is used.</b> All SDK internal state is accessed through
 * public API: {@link #setSessionFactory(McpStreamableServerSession.Factory)}
 * receives the session factory injected by {@code McpAsyncServer}, and
 * {@link McpSchema#deserializeJsonRpcMessage(McpJsonMapper, String)} handles
 * JSON-RPC polymorphic deserialization.
 */
public class RedisSharedTransportProvider implements McpStreamableServerTransportProvider {

    private static final Logger logger = LoggerFactory.getLogger(RedisSharedTransportProvider.class);

    /** SSE event type for JSON-RPC messages sent over the stream. */
    public static final String MESSAGE_EVENT_TYPE = "message";

    private final McpJsonMapper jsonMapper;
    private final String mcpEndpoint;
    private final boolean disallowDelete;
    private final RouterFunction<?> routerFunction;
    private final RedisSessionRegistry sessionRegistry;
    private final ClusterNodeId clusterNodeId;

    // Session management (node-local)
    private final ConcurrentHashMap<String, McpStreamableServerSession> sessions = new ConcurrentHashMap<>();
    private volatile McpStreamableServerSession.Factory sessionFactory;
    private volatile boolean isClosing = false;

    // Context extractor for HTTP request → McpTransportContext
    private final McpTransportContextExtractor<ServerRequest> contextExtractor;

    // Keep-alive scheduler (same mechanism as SDK)
    private final KeepAliveScheduler keepAliveScheduler;

    /**
     * Private constructor — use {@link Builder} to create instances.
     *
     * @param jsonMapper       the JSON mapper for (de)serialization
     * @param mcpEndpoint      the HTTP endpoint path (e.g. {@code /mcp})
     * @param contextExtractor extracts transport context from each request
     * @param disallowDelete    whether DELETE requests should be rejected
     * @param keepAliveInterval keep-alive interval (null to disable)
     * @param sessionRegistry   the Redis session registry
     * @param clusterNodeId     the cluster node ID
     */
    private RedisSharedTransportProvider(
            McpJsonMapper jsonMapper,
            String mcpEndpoint,
            McpTransportContextExtractor<ServerRequest> contextExtractor,
            boolean disallowDelete,
            Duration keepAliveInterval,
            RedisSessionRegistry sessionRegistry,
            ClusterNodeId clusterNodeId) {
        Assert.notNull(jsonMapper, "JsonMapper must not be null");
        Assert.notNull(mcpEndpoint, "Message endpoint must not be null");
        Assert.notNull(contextExtractor, "Context extractor must not be null");
        Assert.notNull(sessionRegistry, "SessionRegistry must not be null");
        Assert.notNull(clusterNodeId, "ClusterNodeId must not be null");

        this.jsonMapper = jsonMapper;
        this.mcpEndpoint = mcpEndpoint;
        this.contextExtractor = contextExtractor;
        this.disallowDelete = disallowDelete;
        this.sessionRegistry = sessionRegistry;
        this.clusterNodeId = clusterNodeId;

        // Build the router function with GET/POST/DELETE handlers
        this.routerFunction = RouterFunctions.route()
                .GET(this.mcpEndpoint, this::handleGet)
                .POST(this.mcpEndpoint, this::handlePost)
                .DELETE(this.mcpEndpoint, this::handleDelete)
                .build();

        // Set up keep-alive scheduler (identical to SDK)
        if (keepAliveInterval != null) {
            this.keepAliveScheduler = KeepAliveScheduler.builder(
                            () -> isClosing ? Flux.empty() : Flux.fromIterable(this.sessions.values()))
                    .initialDelay(keepAliveInterval)
                    .interval(keepAliveInterval)
                    .build();
            this.keepAliveScheduler.start();
        } else {
            this.keepAliveScheduler = null;
        }
    }

    // ------------------------------------------------------------------
    //  McpStreamableServerTransportProvider interface methods
    // ------------------------------------------------------------------

    @Override
    public List<String> protocolVersions() {
        return List.of(
                ProtocolVersions.MCP_2024_11_05,
                ProtocolVersions.MCP_2025_03_26,
                ProtocolVersions.MCP_2025_06_18);
    }

    @Override
    public void setSessionFactory(McpStreamableServerSession.Factory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    @Override
    public Mono<Void> notifyClients(String method, Object params) {
        if (sessions.isEmpty()) {
            logger.debug("No active sessions to broadcast message to");
            return Mono.empty();
        }
        logger.debug("Attempting to broadcast message to {} active sessions", sessions.size());
        return Flux.fromIterable(sessions.values())
                .flatMap(session -> session.sendNotification(method, params)
                        .doOnError(e -> logger.error("Failed to send message to session {}: {}",
                                session.getId(), e.getMessage()))
                        .onErrorComplete())
                .then();
    }

    @Override
    public Mono<Void> closeGracefully() {
        return Mono.defer(() -> {
            this.isClosing = true;
            return Flux.fromIterable(sessions.values())
                    .doFirst(() -> logger.debug("Initiating graceful shutdown with {} active sessions",
                            sessions.size()))
                    .flatMap(session -> {
                        // Close the local session
                        Mono<Void> closeMono = session.closeGracefully();
                        // Also remove from Redis registry
                        Mono<Void> redisMono = sessionRegistry.remove(session.getId()).then();
                        return closeMono.then(redisMono);
                    })
                    .then();
        })
                .then()
                .doOnSuccess(v -> {
                    sessions.clear();
                    if (keepAliveScheduler != null) {
                        keepAliveScheduler.shutdown();
                    }
                    logger.info("RedisSharedTransportProvider gracefully closed");
                });
    }

    // ------------------------------------------------------------------
    //  RouterFunction accessor
    // ------------------------------------------------------------------

    /**
     * Returns the WebFlux router function that defines the transport's HTTP
     * endpoints (GET / POST / DELETE on {@code mcpEndpoint}).
     *
     * @return the configured router function
     */
    public RouterFunction<?> getRouterFunction() {
        return this.routerFunction;
    }

    // ------------------------------------------------------------------
    //  HTTP handlers
    // ------------------------------------------------------------------

    /**
     * Handles GET requests — opens a listening SSE stream for an existing
     * session. Optionally replays missed events if {@code Last-Event-ID}
     * header is present.
     */
    private Mono<ServerResponse> handleGet(ServerRequest request) {
        if (isClosing) {
            return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .bodyValue("Server is shutting down");
        }

        McpTransportContext transportContext = this.contextExtractor.extract(request);

        return Mono.defer(() -> {
            List<MediaType> acceptHeaders = request.headers().asHttpHeaders().getAccept();
            if (!acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM)) {
                return ServerResponse.badRequest().build();
            }
            if (request.headers().header(HttpHeaders.MCP_SESSION_ID).isEmpty()) {
                return ServerResponse.badRequest().build();
            }

            String sessionId = request.headers().asHttpHeaders().getFirst(HttpHeaders.MCP_SESSION_ID);
            McpStreamableServerSession session = this.sessions.get(sessionId);
            if (session == null) {
                return ServerResponse.notFound().build();
            }

            // Replay missed events if Last-Event-ID is present
            if (!request.headers().header(HttpHeaders.LAST_EVENT_ID).isEmpty()) {
                String lastId = request.headers().asHttpHeaders().getFirst(HttpHeaders.LAST_EVENT_ID);
                return ServerResponse.ok()
                        .contentType(MediaType.TEXT_EVENT_STREAM)
                        .body(session.replay(lastId)
                                        .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext)),
                                ServerSentEvent.class);
            }

            // Create a new listening SSE stream
            return ServerResponse.ok()
                    .contentType(MediaType.TEXT_EVENT_STREAM)
                    .body(Flux.<ServerSentEvent<?>>create(sink -> {
                                SseTransport sessionTransport = new SseTransport(sink);
                                McpStreamableServerSession.McpStreamableServerSessionStream listeningStream =
                                        session.listeningStream(sessionTransport);
                                sink.onDispose(listeningStream::close);
                            })
                            .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext)),
                            ServerSentEvent.class);
        }).contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
    }

    /**
     * Handles POST requests — processes incoming JSON-RPC messages from
     * clients. Supports initialize, request, response, and notification
     * message types.
     */
    private Mono<ServerResponse> handlePost(ServerRequest request) {
        if (isClosing) {
            return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .bodyValue("Server is shutting down");
        }

        McpTransportContext transportContext = this.contextExtractor.extract(request);

        // Validate Accept header — must include both JSON and SSE
        List<MediaType> acceptHeaders = request.headers().asHttpHeaders().getAccept();
        if (!(acceptHeaders.contains(MediaType.APPLICATION_JSON)
                && acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM))) {
            return ServerResponse.badRequest().build();
        }

        return request.bodyToMono(String.class)
                .<ServerResponse>flatMap(body -> {
                    try {
                        McpSchema.JSONRPCMessage message =
                                McpSchema.deserializeJsonRpcMessage(jsonMapper, body);

                        // --- Initialize request ---
                        if (message instanceof McpSchema.JSONRPCRequest jsonrpcRequest
                                && jsonrpcRequest.method().equals(McpSchema.METHOD_INITIALIZE)) {

                            var typeReference = new TypeRef<McpSchema.InitializeRequest>() {};
                            McpSchema.InitializeRequest initializeRequest =
                                    jsonMapper.convertValue(jsonrpcRequest.params(), typeReference);

                            McpStreamableServerSession.McpStreamableServerSessionInit init =
                                    this.sessionFactory.startSession(initializeRequest);

                            sessions.put(init.session().getId(), init.session());

                            // Register in Redis
                            Mono<Void> redisRegister = sessionRegistry.register(init.session().getId()).then();

                            return init.initResult()
                                    .flatMap(initializeResult -> redisRegister.thenReturn(initializeResult))
                                    .map(initializeResult -> {
                                        McpSchema.JSONRPCResponse jsonrpcResponse = new McpSchema.JSONRPCResponse(
                                                McpSchema.JSONRPC_VERSION,
                                                jsonrpcRequest.id(),
                                                initializeResult,
                                                null);
                                        try {
                                            return this.jsonMapper.writeValueAsString(jsonrpcResponse);
                                        } catch (IOException e) {
                                            logger.warn("Failed to serialize initResponse", e);
                                            throw Exceptions.propagate(e);
                                        }
                                    })
                                    .flatMap(initResult -> ServerResponse.ok()
                                            .contentType(MediaType.APPLICATION_JSON)
                                            .header(HttpHeaders.MCP_SESSION_ID, init.session().getId())
                                            .bodyValue(initResult));
                        }

                        // --- Non-initialize: require session ID ---
                        if (request.headers().header(HttpHeaders.MCP_SESSION_ID).isEmpty()) {
                            return ServerResponse.badRequest()
                                    .bodyValue(new McpError("Session ID missing"));
                        }

                        String sessionId = request.headers().asHttpHeaders().getFirst(HttpHeaders.MCP_SESSION_ID);
                        McpStreamableServerSession session = sessions.get(sessionId);
                        if (session == null) {
                            return ServerResponse.status(HttpStatus.NOT_FOUND)
                                    .bodyValue(new McpError("Session not found: " + sessionId));
                        }

                        // --- JSON-RPC Response from client ---
                        if (message instanceof McpSchema.JSONRPCResponse jsonrpcResponse) {
                            return session.accept(jsonrpcResponse)
                                    .then(ServerResponse.accepted().build());
                        }

                        // --- JSON-RPC Notification from client ---
                        if (message instanceof McpSchema.JSONRPCNotification jsonrpcNotification) {
                            return session.accept(jsonrpcNotification)
                                    .then(ServerResponse.accepted().build());
                        }

                        // --- JSON-RPC Request (non-initialize) → SSE response stream ---
                        if (message instanceof McpSchema.JSONRPCRequest jsonrpcRequest) {
                            return ServerResponse.ok()
                                    .contentType(MediaType.TEXT_EVENT_STREAM)
                                    .body(Flux.<ServerSentEvent<?>>create(sink -> {
                                                SseTransport st = new SseTransport(sink);
                                                Mono<Void> stream = session.responseStream(jsonrpcRequest, st);
                                                Disposable streamSubscription = stream
                                                        .onErrorComplete(err -> {
                                                            sink.error(err);
                                                            return true;
                                                        })
                                                        .contextWrite(sink.contextView())
                                                        .subscribe();
                                                sink.onCancel(streamSubscription);
                                            })
                                            .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext)),
                                            ServerSentEvent.class);
                        }

                        // --- Unknown message type ---
                        return ServerResponse.badRequest()
                                .bodyValue(new McpError("Unknown message type"));

                    } catch (IllegalArgumentException | IOException e) {
                        logger.error("Failed to deserialize message: {}", e.getMessage());
                        return ServerResponse.badRequest()
                                .bodyValue(new McpError("Invalid message format"));
                    }
                })
                .switchIfEmpty(ServerResponse.badRequest().build())
                .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
    }

    /**
     * Handles DELETE requests — removes a session.
     */
    private Mono<ServerResponse> handleDelete(ServerRequest request) {
        if (isClosing) {
            return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .bodyValue("Server is shutting down");
        }

        McpTransportContext transportContext = this.contextExtractor.extract(request);

        return Mono.defer(() -> {
            if (request.headers().header(HttpHeaders.MCP_SESSION_ID).isEmpty()) {
                return ServerResponse.badRequest().build();
            }
            if (this.disallowDelete) {
                return ServerResponse.status(HttpStatus.METHOD_NOT_ALLOWED).build();
            }

            String sessionId = request.headers().asHttpHeaders().getFirst(HttpHeaders.MCP_SESSION_ID);
            McpStreamableServerSession session = this.sessions.get(sessionId);
            if (session == null) {
                return ServerResponse.notFound().build();
            }

            // Delete the session locally, then remove from Redis
            Mono<Void> redisRemove = sessionRegistry.remove(sessionId).then();

            return session.delete()
                    .then(redisRemove)
                    .doOnSuccess(v -> {
                        sessions.remove(sessionId);
                        logger.info("Session {} deleted (node={})",
                                sessionId, clusterNodeId.getNodeId());
                    })
                    .then(ServerResponse.ok().build());
        }).contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
    }

    // ------------------------------------------------------------------
    //  SSE Transport (inner class)
    // ------------------------------------------------------------------

    /**
     * Adapts a {@link FluxSink} of {@link ServerSentEvent} into an
     * {@link McpStreamableServerTransport}. Each JSON-RPC message is
     * serialized to JSON and pushed as an SSE {@code message} event.
     */
    private class SseTransport implements McpStreamableServerTransport {

        private final FluxSink<ServerSentEvent<?>> sink;

        SseTransport(FluxSink<ServerSentEvent<?>> sink) {
            this.sink = sink;
        }

        @Override
        public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message) {
            return this.sendMessage(message, null);
        }

        @Override
        public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message, String messageId) {
            return Mono.fromSupplier(() -> {
                        try {
                            return jsonMapper.writeValueAsString(message);
                        } catch (IOException e) {
                            throw Exceptions.propagate(e);
                        }
                    })
                    .doOnNext(jsonText -> {
                        ServerSentEvent<Object> event = ServerSentEvent.builder()
                                .id(messageId)
                                .event(MESSAGE_EVENT_TYPE)
                                .data(jsonText)
                                .build();
                        sink.next(event);
                    })
                    .doOnError(e -> {
                        Throwable exception = Exceptions.unwrap(e);
                        sink.error(exception);
                    })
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

    // ------------------------------------------------------------------
    //  Builder
    // ------------------------------------------------------------------

    /**
     * Builder for creating {@link RedisSharedTransportProvider} instances.
     */
    public static class Builder {

        private McpJsonMapper jsonMapper;
        private String mcpEndpoint = "/mcp";
        private McpTransportContextExtractor<ServerRequest> contextExtractor =
                serverRequest -> McpTransportContext.EMPTY;
        private boolean disallowDelete;
        private Duration keepAliveInterval;
        private RedisSessionRegistry sessionRegistry;
        private ClusterNodeId clusterNodeId;

        private Builder() {
        }

        /**
         * Sets the JSON mapper for (de)serialization.
         *
         * @param jsonMapper the mapper (defaults to {@link McpJsonMapper#getDefault()})
         * @return this builder
         */
        public Builder jsonMapper(McpJsonMapper jsonMapper) {
            Assert.notNull(jsonMapper, "McpJsonMapper must not be null");
            this.jsonMapper = jsonMapper;
            return this;
        }

        /**
         * Sets the HTTP endpoint path.
         *
         * @param mcpEndpoint the endpoint path (default {@code /mcp})
         * @return this builder
         */
        public Builder mcpEndpoint(String mcpEndpoint) {
            Assert.notNull(mcpEndpoint, "Message endpoint must not be null");
            this.mcpEndpoint = mcpEndpoint;
            return this;
        }

        /**
         * Sets the context extractor for HTTP request → transport context.
         *
         * @param contextExtractor the extractor (default returns {@link McpTransportContext#EMPTY})
         * @return this builder
         */
        public Builder contextExtractor(McpTransportContextExtractor<ServerRequest> contextExtractor) {
            Assert.notNull(contextExtractor, "contextExtractor must not be null");
            this.contextExtractor = contextExtractor;
            return this;
        }

        /**
         * Sets whether DELETE requests are rejected.
         *
         * @param disallowDelete {@code true} to reject DELETE
         * @return this builder
         */
        public Builder disallowDelete(boolean disallowDelete) {
            this.disallowDelete = disallowDelete;
            return this;
        }

        /**
         * Sets the keep-alive interval.
         *
         * @param keepAliveInterval the interval (null to disable)
         * @return this builder
         */
        public Builder keepAliveInterval(Duration keepAliveInterval) {
            this.keepAliveInterval = keepAliveInterval;
            return this;
        }

        /**
         * Sets the Redis session registry.
         *
         * @param sessionRegistry the registry
         * @return this builder
         */
        public Builder sessionRegistry(RedisSessionRegistry sessionRegistry) {
            this.sessionRegistry = sessionRegistry;
            return this;
        }

        /**
         * Sets the cluster node ID for logging/identification.
         *
         * @param clusterNodeId the node ID
         * @return this builder
         */
        public Builder clusterNodeId(ClusterNodeId clusterNodeId) {
            this.clusterNodeId = clusterNodeId;
            return this;
        }

        /**
         * Builds the provider instance.
         *
         * @return a new {@link RedisSharedTransportProvider}
         */
        public RedisSharedTransportProvider build() {
            Assert.notNull(mcpEndpoint, "Message endpoint must be set");
            return new RedisSharedTransportProvider(
                    jsonMapper == null ? McpJsonMapper.getDefault() : jsonMapper,
                    mcpEndpoint,
                    contextExtractor,
                    disallowDelete,
                    keepAliveInterval,
                    sessionRegistry,
                    clusterNodeId);
        }
    }

    /**
     * Creates a new builder.
     *
     * @return a fresh builder instance
     */
    public static Builder builder() {
        return new Builder();
    }
}
