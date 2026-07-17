package com.mcpgateway.cluster;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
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
import org.springframework.http.codec.ServerSentEvent;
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
 * HTTP entry concerns (routing, Accept-header validation, response building)
 * are handled by {@code McpController}. This provider exposes protocol-level
 * process methods ({@link #processPostRequest}, {@link #processGetRequest},
 * {@link #processDeleteRequest}) that return sealed result types, keeping the
 * provider focused on MCP protocol implementation.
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
    private final boolean disallowDelete;
    private final RedisSessionRegistry sessionRegistry;
    private final ClusterNodeId clusterNodeId;

    // Session management (node-local)
    private final ConcurrentHashMap<String, McpStreamableServerSession> sessions = new ConcurrentHashMap<>();
    private volatile McpStreamableServerSession.Factory sessionFactory;
    private volatile boolean isClosing = false;

    // Keep-alive scheduler (same mechanism as SDK)
    private final KeepAliveScheduler keepAliveScheduler;

    // ------------------------------------------------------------------
    //  Sealed result types
    // ------------------------------------------------------------------

    /**
     * Result of processing a POST request. Sealed interface ensuring the
     * controller handles all possible outcomes.
     */
    public sealed interface McpPostResult {
        /** Initialize succeeded — contains the new session ID and JSON-RPC response body. */
        record InitializeSuccess(String sessionId, String jsonBody) implements McpPostResult {}
        /** Request accepted (JSON-RPC response or notification from client). */
        record Accepted() implements McpPostResult {}
        /** SSE stream for JSON-RPC request responses. */
        record SseStream(Flux<ServerSentEvent<?>> stream) implements McpPostResult {}
        /** Error with HTTP status and message. */
        record Error(HttpStatus status, String message) implements McpPostResult {}
    }

    /**
     * Result of processing a GET request. Sealed interface ensuring the
     * controller handles all possible outcomes.
     */
    public sealed interface McpGetResult {
        /** SSE listening or replay stream. */
        record SseStream(Flux<ServerSentEvent<?>> stream) implements McpGetResult {}
        /** Session not found. */
        record NotFound() implements McpGetResult {}
        /** Error with HTTP status and message. */
        record Error(HttpStatus status, String message) implements McpGetResult {}
    }

    /**
     * Result of processing a DELETE request. Sealed interface ensuring the
     * controller handles all possible outcomes.
     */
    public sealed interface McpDeleteResult {
        /** Session deleted successfully. */
        record Ok() implements McpDeleteResult {}
        /** Session not found. */
        record NotFound() implements McpDeleteResult {}
        /** DELETE method not allowed. */
        record MethodNotAllowed() implements McpDeleteResult {}
        /** Error with HTTP status and message. */
        record Error(HttpStatus status, String message) implements McpDeleteResult {}
    }

    // ------------------------------------------------------------------
    //  Constructor
    // ------------------------------------------------------------------

    /**
     * Private constructor — use {@link Builder} to create instances.
     *
     * @param jsonMapper        the JSON mapper for (de)serialization
     * @param disallowDelete    whether DELETE requests should be rejected
     * @param keepAliveInterval keep-alive interval (null to disable)
     * @param sessionRegistry   the Redis session registry
     * @param clusterNodeId     the cluster node ID
     */
    private RedisSharedTransportProvider(
            McpJsonMapper jsonMapper,
            boolean disallowDelete,
            Duration keepAliveInterval,
            RedisSessionRegistry sessionRegistry,
            ClusterNodeId clusterNodeId) {
        Assert.notNull(jsonMapper, "JsonMapper must not be null");
        Assert.notNull(sessionRegistry, "SessionRegistry must not be null");
        Assert.notNull(clusterNodeId, "ClusterNodeId must not be null");

        this.jsonMapper = jsonMapper;
        this.disallowDelete = disallowDelete;
        this.sessionRegistry = sessionRegistry;
        this.clusterNodeId = clusterNodeId;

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
    //  Protocol-level process methods
    // ------------------------------------------------------------------

    /**
     * Processes a POST request containing a JSON-RPC message. Handles
     * initialize, request, response, and notification message types.
     * <p>
     * The caller (typically {@code McpController}) is responsible for
     * validating the Accept header and extracting the session ID from
     * the MCP-Session-Id header.
     *
     * @param body             the raw JSON-RPC request body
     * @param sessionId        the session ID from the MCP-Session-Id header (may be null)
     * @param transportContext the transport context for security propagation
     * @return a {@link McpPostResult} describing the outcome
     */
    public Mono<McpPostResult> processPostRequest(
            String body, String sessionId, McpTransportContext transportContext) {

        if (isClosing) {
            return Mono.<McpPostResult>just(new McpPostResult.Error(
                            HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down"))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        if (body == null || body.isBlank()) {
            return Mono.<McpPostResult>just(new McpPostResult.Error(
                            HttpStatus.BAD_REQUEST, "Empty request body"))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        return Mono.defer(() -> {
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
                            .<McpPostResult>map(initializeResult -> {
                                McpSchema.JSONRPCResponse jsonrpcResponse = new McpSchema.JSONRPCResponse(
                                        McpSchema.JSONRPC_VERSION,
                                        jsonrpcRequest.id(),
                                        initializeResult,
                                        null);
                                try {
                                    String jsonResponse = this.jsonMapper.writeValueAsString(jsonrpcResponse);
                                    return new McpPostResult.InitializeSuccess(init.session().getId(), jsonResponse);
                                } catch (IOException e) {
                                    logger.warn("Failed to serialize initResponse", e);
                                    throw Exceptions.propagate(e);
                                }
                            });
                }

                // --- Non-initialize: require session ID ---
                if (sessionId == null || sessionId.isBlank()) {
                    return Mono.<McpPostResult>just(new McpPostResult.Error(
                            HttpStatus.BAD_REQUEST, "Session ID missing"));
                }

                McpStreamableServerSession session = sessions.get(sessionId);
                if (session == null) {
                    return Mono.<McpPostResult>just(new McpPostResult.Error(
                            HttpStatus.NOT_FOUND, "Session not found: " + sessionId));
                }

                // --- JSON-RPC Response from client ---
                if (message instanceof McpSchema.JSONRPCResponse jsonrpcResponse) {
                    return session.accept(jsonrpcResponse)
                            .then(Mono.<McpPostResult>just(new McpPostResult.Accepted()));
                }

                // --- JSON-RPC Notification from client ---
                if (message instanceof McpSchema.JSONRPCNotification jsonrpcNotification) {
                    return session.accept(jsonrpcNotification)
                            .then(Mono.<McpPostResult>just(new McpPostResult.Accepted()));
                }

                // --- JSON-RPC Request (non-initialize) -> SSE response stream ---
                if (message instanceof McpSchema.JSONRPCRequest jsonrpcRequest) {
                    Flux<ServerSentEvent<?>> sseFlux = Flux.<ServerSentEvent<?>>create(sink -> {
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
                            .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
                    return Mono.<McpPostResult>just(new McpPostResult.SseStream(sseFlux));
                }

                // --- Unknown message type ---
                return Mono.<McpPostResult>just(new McpPostResult.Error(
                        HttpStatus.BAD_REQUEST, "Unknown message type"));

            } catch (IllegalArgumentException | IOException e) {
                logger.error("Failed to deserialize message: {}", e.getMessage());
                return Mono.<McpPostResult>just(new McpPostResult.Error(
                        HttpStatus.BAD_REQUEST, "Invalid message format"));
            }
        })
        .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
    }

    /**
     * Processes a GET request to open a listening SSE stream for an existing
     * session. Optionally replays missed events if {@code lastEventId} is
     * present.
     *
     * @param sessionId        the session ID
     * @param lastEventId      the Last-Event-ID header value (null if not present)
     * @param transportContext the transport context for security propagation
     * @return a {@link McpGetResult} describing the outcome
     */
    public Mono<McpGetResult> processGetRequest(
            String sessionId, String lastEventId, McpTransportContext transportContext) {

        if (isClosing) {
            return Mono.<McpGetResult>just(new McpGetResult.Error(
                            HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down"))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        if (sessionId == null || sessionId.isBlank()) {
            return Mono.<McpGetResult>just(new McpGetResult.Error(
                            HttpStatus.BAD_REQUEST, "Session ID missing"))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        McpStreamableServerSession session = sessions.get(sessionId);
        if (session == null) {
            return Mono.<McpGetResult>just(new McpGetResult.NotFound())
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        // Replay missed events if Last-Event-ID is present
        if (lastEventId != null && !lastEventId.isBlank()) {
            Flux<ServerSentEvent<?>> sseFlux = session.replay(lastEventId)
                    .<ServerSentEvent<?>>map(msg -> {
                        try {
                            return ServerSentEvent.builder()
                                    .event(MESSAGE_EVENT_TYPE)
                                    .data(jsonMapper.writeValueAsString(msg))
                                    .build();
                        } catch (IOException e) {
                            throw Exceptions.propagate(e);
                        }
                    })
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
            return Mono.<McpGetResult>just(new McpGetResult.SseStream(sseFlux))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        // Create a new listening SSE stream
        Flux<ServerSentEvent<?>> sseFlux = Flux.<ServerSentEvent<?>>create(sink -> {
                    SseTransport sessionTransport = new SseTransport(sink);
                    McpStreamableServerSession.McpStreamableServerSessionStream listeningStream =
                            session.listeningStream(sessionTransport);
                    sink.onDispose(listeningStream::close);
                })
                .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        return Mono.<McpGetResult>just(new McpGetResult.SseStream(sseFlux))
                .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
    }

    /**
     * Processes a DELETE request to remove a session.
     *
     * @param sessionId        the session ID
     * @param transportContext the transport context for security propagation
     * @return a {@link McpDeleteResult} describing the outcome
     */
    public Mono<McpDeleteResult> processDeleteRequest(
            String sessionId, McpTransportContext transportContext) {

        if (isClosing) {
            return Mono.<McpDeleteResult>just(new McpDeleteResult.Error(
                            HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down"))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        if (sessionId == null || sessionId.isBlank()) {
            return Mono.<McpDeleteResult>just(new McpDeleteResult.Error(
                            HttpStatus.BAD_REQUEST, "Session ID missing"))
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        if (this.disallowDelete) {
            return Mono.<McpDeleteResult>just(new McpDeleteResult.MethodNotAllowed())
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
        }

        McpStreamableServerSession session = this.sessions.get(sessionId);
        if (session == null) {
            return Mono.<McpDeleteResult>just(new McpDeleteResult.NotFound())
                    .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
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
                .<McpDeleteResult>thenReturn(new McpDeleteResult.Ok())
                .contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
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
            return new RedisSharedTransportProvider(
                    jsonMapper == null ? McpJsonMapper.getDefault() : jsonMapper,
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
