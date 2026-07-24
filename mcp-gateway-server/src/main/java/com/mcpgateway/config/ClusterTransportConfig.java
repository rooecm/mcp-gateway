package com.mcpgateway.config;

import com.mcpgateway.sync.ClusterNodeId;
import com.mcpgateway.transport.McpTransportRequestProcessor;
import com.mcpgateway.session.RedisSessionRegistry;
import com.mcpgateway.session.RedisSharedSessionManager;
import com.mcpgateway.session.RedisSharedTransportProvider;
import io.modelcontextprotocol.json.McpJsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Transport configuration providing a {@link RedisSharedTransportProvider}
 * bean (implementing {@code McpStreamableServerTransportProvider}) that
 * integrates with Redis for cross-node session metadata sharing.
 * <p>
 * The provider is functionally equivalent to the SDK's
 * {@code WebFluxStreamableServerTransportProvider} but adds Redis session
 * registry hooks for cluster-wide session visibility.
 * <p>
 * HTTP entry concerns (routing, Accept-header validation, response building)
 * are handled by {@code McpController}, which delegates protocol processing to
 * {@link McpTransportRequestProcessor}. Spring AI's auto-configuration has been
 * fully removed (Phase 2 decoupling); the {@code McpAsyncServer} bean is now
 * built manually by {@code McpServerBootstrap}, making this configuration the
 * sole provider of the transport provider bean.
 */
@Configuration
public class ClusterTransportConfig {

    private static final Logger log = LoggerFactory.getLogger(ClusterTransportConfig.class);

    @Bean
    public RedisSharedSessionManager redisSharedSessionManager(
            RedisSessionRegistry sessionRegistry, ClusterNodeId clusterNodeId) {
        return new RedisSharedSessionManager(sessionRegistry, clusterNodeId);
    }

    @Bean
    public McpTransportRequestProcessor mcpTransportRequestProcessor(
            RedisSharedSessionManager sessionManager,
            @Value("${mcp.gateway.cluster.transport.disallow-delete:false}") boolean disallowDelete) {
        return new McpTransportRequestProcessor(
                McpJsonMapper.getDefault(), sessionManager, disallowDelete);
    }

    @Bean
    public RedisSharedTransportProvider redisSharedTransportProvider(
            RedisSharedSessionManager sessionManager,
            @Value("${mcp.gateway.cluster.transport.keep-alive-interval:#{null}}") Duration keepAlive) {

        log.info("Creating RedisSharedTransportProvider (keepAlive={})", keepAlive);

        return RedisSharedTransportProvider.builder()
                .keepAliveInterval(keepAlive)
                .sessionManager(sessionManager)
                .build();
    }
}
