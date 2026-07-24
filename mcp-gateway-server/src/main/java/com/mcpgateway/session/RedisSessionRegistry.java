package com.mcpgateway.session;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.sync.ClusterNodeId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Optional;

/**
 * Manages MCP Session metadata in Redis for cross-node visibility.
 * <p>
 * Each node registers its local sessions to Redis with a TTL so that other
 * nodes can discover active sessions and perform monitoring/cleanup. The
 * session <em>instance</em> itself remains node-local because SSE streams
 * cannot be shared across nodes; only the lightweight metadata is replicated.
 */
@Component
public class RedisSessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(RedisSessionRegistry.class);

    private static final String KEY_PREFIX = "mcp:session:";

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ClusterNodeId clusterNodeId;
    private final ObjectMapper objectMapper;
    private final Duration sessionTtl;

    /**
     * Constructs the registry.
     *
     * @param redisTemplate  the reactive Redis template (qualified by name)
     * @param clusterNodeId  the unique node ID for this instance
     * @param objectMapper   the Jackson mapper for JSON serialization
     * @param sessionTtl     the TTL for session entries in Redis
     */
    public RedisSessionRegistry(
            @Qualifier("clusterRedisTemplate") ReactiveRedisTemplate<String, String> redisTemplate,
            ClusterNodeId clusterNodeId,
            ObjectMapper objectMapper,
            @Value("${mcp.gateway.cluster.session-ttl:3600s}") Duration sessionTtl) {
        this.redisTemplate = redisTemplate;
        this.clusterNodeId = clusterNodeId;
        this.objectMapper = objectMapper;
        this.sessionTtl = sessionTtl;
    }

    /**
     * Registers a session in Redis with the configured TTL.
     *
     * @param sessionId the MCP session ID to register
     * @return a {@link Mono} emitting {@code true} on success
     */
    public Mono<Boolean> register(String sessionId) {
        SessionMetadata metadata = new SessionMetadata(
                sessionId, clusterNodeId.getNodeId(), System.currentTimeMillis());
        try {
            String json = objectMapper.writeValueAsString(metadata);
            return redisTemplate.opsForValue()
                    .set(KEY_PREFIX + sessionId, json, sessionTtl)
                    .doOnSuccess(ok -> log.debug("Registered session {} in Redis (node={}, ttl={})",
                            sessionId, clusterNodeId.getNodeId(), sessionTtl))
                    .onErrorResume(e -> {
                        log.error("Failed to register session {} in Redis: {}", sessionId, e.getMessage());
                        return Mono.just(false);
                    });
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize session metadata for {}: {}", sessionId, e.getMessage());
            return Mono.just(false);
        }
    }

    /**
     * Retrieves session metadata from Redis.
     *
     * @param sessionId the MCP session ID to look up
     * @return a {@link Mono} emitting an {@link Optional} containing the metadata,
     *         or empty if not found
     */
    public Mono<Optional<SessionMetadata>> retrieve(String sessionId) {
        return redisTemplate.opsForValue()
                .get(KEY_PREFIX + sessionId)
                .map(json -> {
                    try {
                        return Optional.of(objectMapper.readValue(json, SessionMetadata.class));
                    } catch (JsonProcessingException e) {
                        log.error("Failed to deserialize session metadata for {}: {}", sessionId, e.getMessage());
                        return Optional.<SessionMetadata>empty();
                    }
                })
                .defaultIfEmpty(Optional.empty())
                .onErrorResume(e -> {
                    log.error("Failed to retrieve session {} from Redis: {}", sessionId, e.getMessage());
                    return Mono.just(Optional.empty());
                });
    }

    /**
     * Removes a session from Redis.
     *
     * @param sessionId the MCP session ID to remove
     * @return a {@link Mono} emitting {@code true} on success
     */
    public Mono<Boolean> remove(String sessionId) {
        return redisTemplate.delete(KEY_PREFIX + sessionId)
                .map(count -> count > 0)
                .doOnSuccess(removed -> {
                    if (removed) {
                        log.debug("Removed session {} from Redis", sessionId);
                    }
                })
                .onErrorResume(e -> {
                    log.error("Failed to remove session {} from Redis: {}", sessionId, e.getMessage());
                    return Mono.just(false);
                });
    }

    /**
     * Refreshes the TTL of an existing session entry.
     *
     * @param sessionId the MCP session ID to renew
     * @return a {@link Mono} emitting {@code true} on success
     */
    public Mono<Boolean> renew(String sessionId) {
        return redisTemplate.expire(KEY_PREFIX + sessionId, sessionTtl)
                .doOnSuccess(ok -> {
                    if (ok) {
                        log.trace("Renewed session {} TTL in Redis", sessionId);
                    }
                })
                .onErrorResume(e -> {
                    log.error("Failed to renew session {} TTL in Redis: {}", sessionId, e.getMessage());
                    return Mono.just(false);
                });
    }
}
