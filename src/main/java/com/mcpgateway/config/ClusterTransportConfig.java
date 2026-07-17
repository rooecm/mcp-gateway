package com.mcpgateway.config;

import com.mcpgateway.cluster.ClusterNodeId;
import com.mcpgateway.cluster.RedisSessionRegistry;
import com.mcpgateway.cluster.RedisSharedTransportProvider;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Transport configuration providing a {@link RedisSharedTransportProvider}
 * bean (implementing {@code McpStreamableServerTransportProvider}) that
 * integrates with Redis for cross-node session metadata sharing.
 * <p>
 * The provider is functionally equivalent to the SDK's
 * {@code WebFluxStreamableServerTransportProvider} but adds Redis session
 * registry hooks for cluster-wide session visibility.
 * <p>
 * The Spring AI auto-configuration
 * ({@code McpServerStreamableHttpWebFluxAutoConfiguration}) is excluded in
 * {@code application.yml} so that this configuration is the sole provider of
 * the transport provider and router function beans.
 */
@Configuration
public class ClusterTransportConfig {

    private static final Logger log = LoggerFactory.getLogger(ClusterTransportConfig.class);

    /**
     * Creates the {@link RedisSharedTransportProvider} bean.
     * <p>
     * The context extractor reads the {@code X-API-Key} header from each
     * incoming MCP HTTP request and propagates it via
     * {@link McpTransportContext} so that tool handlers can access the API
     * key through {@code exchange.transportContext().get("apiKey")}.
     *
     * @param sessionRegistry the Redis session registry for cross-node session visibility
     * @param clusterNodeId   the cluster node ID
     * @param mcpEndpoint     the MCP HTTP endpoint path
     * @param keepAlive       the keep-alive interval (null to disable)
     * @param disallowDelete  whether DELETE requests are rejected
     * @return the configured transport provider
     */
    @Bean
    public RedisSharedTransportProvider redisSharedTransportProvider(
            RedisSessionRegistry sessionRegistry,
            ClusterNodeId clusterNodeId,
            @Value("${mcp.gateway.cluster.transport.mcp-endpoint:/mcp}") String mcpEndpoint,
            @Value("${mcp.gateway.cluster.transport.keep-alive-interval:#{null}}") Duration keepAlive,
            @Value("${mcp.gateway.cluster.transport.disallow-delete:false}") boolean disallowDelete) {

        McpTransportContextExtractor<ServerRequest> contextExtractor = serverRequest -> {
            String apiKey = serverRequest.headers().firstHeader("X-API-Key");
            Map<String, Object> contextMap = new HashMap<>();
            if (apiKey != null && !apiKey.isBlank()) {
                contextMap.put("apiKey", apiKey);
            }
            return McpTransportContext.create(contextMap);
        };

        log.info("Creating RedisSharedTransportProvider (endpoint={}, keepAlive={}, disallowDelete={})",
                mcpEndpoint, keepAlive, disallowDelete);

        return RedisSharedTransportProvider.builder()
                .mcpEndpoint(mcpEndpoint)
                .contextExtractor(contextExtractor)
                .keepAliveInterval(keepAlive)
                .disallowDelete(disallowDelete)
                .sessionRegistry(sessionRegistry)
                .clusterNodeId(clusterNodeId)
                .build();
    }

    /**
     * Creates the {@link RouterFunction} bean from the transport provider's
     * router function. This is necessary because the Spring AI auto-configuration
     * (which normally creates the router function) is excluded.
     *
     * @param provider the transport provider
     * @return the router function for MCP HTTP endpoints
     */
    @Bean
    public RouterFunction<?> mcpClusterRouterFunction(RedisSharedTransportProvider provider) {
        return provider.getRouterFunction();
    }
}
