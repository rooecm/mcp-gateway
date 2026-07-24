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

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Owns node-local MCP sessions and their Redis metadata lifecycle. */
public class RedisSharedSessionManager {

    private static final Logger logger = LoggerFactory.getLogger(RedisSharedSessionManager.class);

    private final ConcurrentHashMap<String, SessionEntry> sessions = new ConcurrentHashMap<>();
    private final RedisSessionRegistry sessionRegistry;
    private final ClusterNodeId clusterNodeId;

    private static final Duration STALE_SESSION_CLEANUP_INTERVAL = Duration.ofMinutes(5);
    private static final Duration STALE_SESSION_TIMEOUT = Duration.ofMinutes(30);
    private static final Duration REDIS_RENEWAL_INTERVAL = Duration.ofMinutes(10);

    private volatile McpStreamableServerSession.Factory sessionFactory;
    private volatile boolean closing;
    private final ScheduledExecutorService cleanupScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "mcp-session-cleanup");
                t.setDaemon(true);
                return t;
            });

    public RedisSharedSessionManager(RedisSessionRegistry sessionRegistry, ClusterNodeId clusterNodeId) {
        Assert.notNull(sessionRegistry, "SessionRegistry must not be null");
        Assert.notNull(clusterNodeId, "ClusterNodeId must not be null");
        this.sessionRegistry = sessionRegistry;
        this.clusterNodeId = clusterNodeId;

        cleanupScheduler.scheduleAtFixedRate(
                this::cleanupStaleSessions,
                STALE_SESSION_CLEANUP_INTERVAL.toMinutes(),
                STALE_SESSION_CLEANUP_INTERVAL.toMinutes(),
                TimeUnit.MINUTES);
    }

    public void setSessionFactory(McpStreamableServerSession.Factory sessionFactory) {
        Assert.notNull(sessionFactory, "SessionFactory must not be null");
        this.sessionFactory = sessionFactory;
    }

    public boolean isClosing() {
        return closing;
    }

    public Optional<McpStreamableServerSession> findSession(String sessionId) {
        SessionEntry entry = sessions.get(sessionId);
        if (entry != null) {
            entry.touch();
            if (entry.needsRenewal(REDIS_RENEWAL_INTERVAL)) {
                sessionRegistry.renew(sessionId).subscribe();
                entry.markRenewed();
            }
            return Optional.of(entry.session());
        }
        return Optional.empty();
    }

    Flux<McpSession> activeSessions() {
        return Flux.defer(() -> closing
                ? Flux.empty()
                : Flux.fromIterable(sessions.values())
                        .map(SessionEntry::session)
                        .cast(McpSession.class));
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
            sessions.put(sessionId, new SessionEntry(init.session()));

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
                .map(SessionEntry::session)
                .flatMap(session -> session.sendNotification(method, params)
                        .doOnError(error -> logger.error("Failed to send message to session {}: {}",
                                session.getId(), error.getMessage()))
                        .onErrorComplete())
                .then();
    }

    public Mono<Boolean> deleteSession(String sessionId) {
        return Mono.defer(() -> {
            SessionEntry entry = sessions.get(sessionId);
            if (entry == null) {
                return Mono.just(false);
            }

            return entry.session().delete()
                    .then(sessionRegistry.remove(sessionId).then())
                    .doOnSuccess(ignored -> {
                        sessions.remove(sessionId, entry);
                        logger.info("Session {} deleted (node={})", sessionId, clusterNodeId.getNodeId());
                    })
                    .thenReturn(true);
        });
    }

    public Mono<Void> closeGracefully() {
        return Mono.defer(() -> {
            closing = true;
            cleanupScheduler.shutdown();
            return Flux.fromIterable(sessions.values())
                    .map(SessionEntry::session)
                    .doFirst(() -> logger.debug("Initiating graceful shutdown with {} active sessions",
                            sessions.size()))
                    .flatMap(session -> session.closeGracefully()
                            .then(sessionRegistry.remove(session.getId()).then()))
                    .then();
        }).doOnSuccess(ignored -> sessions.clear());
    }

    /**
     * Removes sessions that have not been accessed for longer than
     * {@link #STALE_SESSION_TIMEOUT} (e.g. the client disconnected
     * without sending DELETE).
     * <p>
     * Also renews Redis TTL for sessions that are still active.
     */
    private void cleanupStaleSessions() {
        if (closing) {
            return;
        }
        Instant cutoff = Instant.now().minus(STALE_SESSION_TIMEOUT);
        sessions.forEach((id, entry) -> {
            try {
                if (entry.lastAccessedAt().isBefore(cutoff)) {
                    logger.info("Removing stale session {} (idle for {})",
                            id, Duration.between(entry.lastAccessedAt(), Instant.now()));
                    entry.session().close();
                    sessionRegistry.remove(id).subscribe();
                    sessions.remove(id, entry);
                } else if (entry.needsRenewal(REDIS_RENEWAL_INTERVAL)) {
                    // Renew Redis TTL for active sessions that weren't renewed via findSession
                    // (e.g. keep-alive pings from KeepAliveScheduler don't go through findSession)
                    sessionRegistry.renew(id).subscribe();
                    entry.markRenewed();
                }
            } catch (Exception e) {
                logger.warn("Error cleaning up session {}: {}", id, e.getMessage());
            }
        });
    }

    /**
     * Wraps a session with its last access timestamp for idle timeout detection.
     */
    private static final class SessionEntry {
        private final McpStreamableServerSession session;
        private volatile Instant lastAccessedAt;
        private volatile Instant lastRenewedAt;

        SessionEntry(McpStreamableServerSession session) {
            this.session = session;
            Instant now = Instant.now();
            this.lastAccessedAt = now;
            this.lastRenewedAt = now;
        }

        McpStreamableServerSession session() {
            return session;
        }

        Instant lastAccessedAt() {
            return lastAccessedAt;
        }

        void touch() {
            this.lastAccessedAt = Instant.now();
        }

        boolean needsRenewal(Duration interval) {
            return Duration.between(lastRenewedAt, Instant.now()).compareTo(interval) > 0;
        }

        void markRenewed() {
            this.lastRenewedAt = Instant.now();
        }
    }

    public record InitializedSession(String sessionId, McpSchema.InitializeResult result) {}
}
