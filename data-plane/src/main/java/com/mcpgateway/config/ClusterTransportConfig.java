package com.mcpgateway.config;

import com.mcpgateway.cluster.ClusterNodeId;
import com.mcpgateway.cluster.RedisSessionRegistry;
import com.mcpgateway.cluster.RedisSharedTransportProvider;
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
 * are handled by {@code McpController}, which delegates to the provider's
 * process methods. The Spring AI auto-configuration
 * ({@code McpServerStreamableHttpWebFluxAutoConfiguration}) is excluded in
 * {@code application.yml} so that this configuration is the sole provider of
 * the transport provider bean.
 */
@Configuration
public class ClusterTransportConfig {

    private static final Logger log = LoggerFactory.getLogger(ClusterTransportConfig.class);

    /**
     * Creates the {@link RedisSharedTransportProvider} bean.
     * <p>
     * The transport context (including the API key) is extracted by
     * {@code McpController} from each incoming HTTP request and passed to
     * the provider's process methods, which propagate it via
     * {@link io.modelcontextprotocol.common.McpTransportContext} so that
     * tool handlers can access the API key through
     * {@code exchange.transportContext().get("apiKey")}.
     *
     * @param sessionRegistry the Redis session registry for cross-node session visibility
     * @param clusterNodeId   the cluster node ID
     * @param keepAlive       the keep-alive interval (null to disable)
     * @param disallowDelete  whether DELETE requests are rejected
     * @return the configured transport provider
     */
    @Bean
    public RedisSharedTransportProvider redisSharedTransportProvider(
            RedisSessionRegistry sessionRegistry,
            ClusterNodeId clusterNodeId,
            @Value("${mcp.gateway.cluster.transport.keep-alive-interval:#{null}}") Duration keepAlive,
            @Value("${mcp.gateway.cluster.transport.disallow-delete:false}") boolean disallowDelete) {

        log.info("Creating RedisSharedTransportProvider (keepAlive={}, disallowDelete={})",
                keepAlive, disallowDelete);

        return RedisSharedTransportProvider.builder()
                .keepAliveInterval(keepAlive)
                .disallowDelete(disallowDelete)
                .sessionRegistry(sessionRegistry)
                .clusterNodeId(clusterNodeId)
                .build();
    }
}
