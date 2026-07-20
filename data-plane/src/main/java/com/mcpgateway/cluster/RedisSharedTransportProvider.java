package com.mcpgateway.cluster;

import io.modelcontextprotocol.spec.McpStreamableServerSession;
import io.modelcontextprotocol.spec.McpStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.ProtocolVersions;
import io.modelcontextprotocol.util.Assert;
import io.modelcontextprotocol.util.KeepAliveScheduler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

/** MCP transport provider backed by node-local sessions with Redis-shared metadata. */
public class RedisSharedTransportProvider implements McpStreamableServerTransportProvider {

    private static final Logger logger = LoggerFactory.getLogger(RedisSharedTransportProvider.class);

    private final RedisSharedSessionManager sessionManager;
    private final KeepAliveScheduler keepAliveScheduler;

    private RedisSharedTransportProvider(
            RedisSharedSessionManager sessionManager, Duration keepAliveInterval) {
        Assert.notNull(sessionManager, "SessionManager must not be null");
        this.sessionManager = sessionManager;

        if (keepAliveInterval != null) {
            this.keepAliveScheduler = KeepAliveScheduler.builder(sessionManager::activeSessions)
                    .initialDelay(keepAliveInterval)
                    .interval(keepAliveInterval)
                    .build();
            this.keepAliveScheduler.start();
        }
        else {
            this.keepAliveScheduler = null;
        }
    }

    @Override
    public List<String> protocolVersions() {
        return List.of(
                ProtocolVersions.MCP_2024_11_05,
                ProtocolVersions.MCP_2025_03_26,
                ProtocolVersions.MCP_2025_06_18);
    }

    @Override
    public void setSessionFactory(McpStreamableServerSession.Factory sessionFactory) {
        sessionManager.setSessionFactory(sessionFactory);
    }

    @Override
    public Mono<Void> notifyClients(String method, Object params) {
        return sessionManager.notifyClients(method, params);
    }

    @Override
    public Mono<Void> closeGracefully() {
        return sessionManager.closeGracefully()
                .doOnSuccess(ignored -> {
                    if (keepAliveScheduler != null) {
                        keepAliveScheduler.shutdown();
                    }
                    logger.info("RedisSharedTransportProvider gracefully closed");
                });
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {

        private RedisSharedSessionManager sessionManager;
        private Duration keepAliveInterval;

        private Builder() {
        }

        public Builder sessionManager(RedisSharedSessionManager sessionManager) {
            this.sessionManager = sessionManager;
            return this;
        }

        public Builder keepAliveInterval(Duration keepAliveInterval) {
            this.keepAliveInterval = keepAliveInterval;
            return this;
        }

        public RedisSharedTransportProvider build() {
            return new RedisSharedTransportProvider(sessionManager, keepAliveInterval);
        }
    }
}
