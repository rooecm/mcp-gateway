package com.mcpgateway.session;

import com.mcpgateway.sync.ClusterNodeId;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSession;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import io.modelcontextprotocol.util.Assert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Owns node-local MCP sessions and their Redis metadata lifecycle. */
public class RedisSharedSessionManager {

    private static final Logger logger = LoggerFactory.getLogger(RedisSharedSessionManager.class);

    private final ConcurrentHashMap<String, McpStreamableServerSession> sessions = new ConcurrentHashMap<>();
    private final RedisSessionRegistry sessionRegistry;
    private final ClusterNodeId clusterNodeId;

    private volatile McpStreamableServerSession.Factory sessionFactory;
    private volatile boolean closing;

    public RedisSharedSessionManager(RedisSessionRegistry sessionRegistry, ClusterNodeId clusterNodeId) {
        Assert.notNull(sessionRegistry, "SessionRegistry must not be null");
        Assert.notNull(clusterNodeId, "ClusterNodeId must not be null");
        this.sessionRegistry = sessionRegistry;
        this.clusterNodeId = clusterNodeId;
    }

    public void setSessionFactory(McpStreamableServerSession.Factory sessionFactory) {
        Assert.notNull(sessionFactory, "SessionFactory must not be null");
        this.sessionFactory = sessionFactory;
    }

    public boolean isClosing() {
        return closing;
    }

    public Optional<McpStreamableServerSession> findSession(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    Flux<McpSession> activeSessions() {
        return Flux.defer(() -> closing
                ? Flux.empty()
                : Flux.fromIterable(sessions.values()).cast(McpSession.class));
    }

    public Mono<InitializedSession> initialize(McpSchema.InitializeRequest initializeRequest) {
        return Mono.defer(() -> {
            McpStreamableServerSession.Factory currentFactory = sessionFactory;
            if (currentFactory == null) {
                return Mono.error(new IllegalStateException("SessionFactory has not been configured"));
            }

            McpStreamableServerSession.McpStreamableServerSessionInit init =
                    currentFactory.startSession(initializeRequest);
            String sessionId = init.session().getId();
            sessions.put(sessionId, init.session());

            return init.initResult()
                    .flatMap(result -> sessionRegistry.register(sessionId)
                            .thenReturn(new InitializedSession(sessionId, result)));
        });
    }

    public Mono<Void> notifyClients(String method, Object params) {
        if (sessions.isEmpty()) {
            logger.debug("No active sessions to broadcast message to");
            return Mono.empty();
        }

        logger.debug("Attempting to broadcast message to {} active sessions", sessions.size());
        return Flux.fromIterable(sessions.values())
                .flatMap(session -> session.sendNotification(method, params)
                        .doOnError(error -> logger.error("Failed to send message to session {}: {}",
                                session.getId(), error.getMessage()))
                        .onErrorComplete())
                .then();
    }

    public Mono<Boolean> deleteSession(String sessionId) {
        return Mono.defer(() -> {
            McpStreamableServerSession session = sessions.get(sessionId);
            if (session == null) {
                return Mono.just(false);
            }

            return session.delete()
                    .then(sessionRegistry.remove(sessionId).then())
                    .doOnSuccess(ignored -> {
                        sessions.remove(sessionId, session);
                        logger.info("Session {} deleted (node={})", sessionId, clusterNodeId.getNodeId());
                    })
                    .thenReturn(true);
        });
    }

    public Mono<Void> closeGracefully() {
        return Mono.defer(() -> {
            closing = true;
            return Flux.fromIterable(sessions.values())
                    .doFirst(() -> logger.debug("Initiating graceful shutdown with {} active sessions",
                            sessions.size()))
                    .flatMap(session -> session.closeGracefully()
                            .then(sessionRegistry.remove(session.getId()).then()))
                    .then();
        }).doOnSuccess(ignored -> sessions.clear());
    }

    public record InitializedSession(String sessionId, McpSchema.InitializeResult result) {}
}
