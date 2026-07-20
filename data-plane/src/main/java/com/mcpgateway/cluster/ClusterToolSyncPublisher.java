package com.mcpgateway.cluster;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Publishes tool synchronisation messages to a Redis Pub/Sub channel.
 * <p>
 * When a node registers, unregisters, or re-registers a tool via the
 * management API, the corresponding method on
 * {@link com.mcpgateway.mcp.tool.McpToolRegistrationService} calls this
 * publisher to notify other cluster nodes of the change.
 * <p>
 * All publish operations are reactive and swallow errors so that a Redis
 * outage never blocks the core tool management flow.
 */
@Component
public class ClusterToolSyncPublisher {

    private static final Logger log = LoggerFactory.getLogger(ClusterToolSyncPublisher.class);

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ClusterNodeId clusterNodeId;
    private final ObjectMapper objectMapper;

    /**
     * Constructs the publisher.
     *
     * @param redisTemplate  the reactive Redis template for publishing (qualified by name
     *                       to avoid ambiguity with Spring Boot's auto-configured templates)
     * @param clusterNodeId  the unique node ID used as the message originator
     * @param objectMapper   the Jackson mapper for JSON serialization
     */
    public ClusterToolSyncPublisher(
            @Qualifier("clusterRedisTemplate") ReactiveRedisTemplate<String, String> redisTemplate,
            ClusterNodeId clusterNodeId,
            ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.clusterNodeId = clusterNodeId;
        this.objectMapper = objectMapper;
    }

    /**
     * Publishes a tool registration notification.
     *
     * @param toolId the database ID of the newly registered tool
     * @return a {@link Mono} that completes when the message is published (or swallowed on error)
     */
    public Mono<Void> publishRegister(Long toolId) {
        ClusterToolSyncMessage msg = new ClusterToolSyncMessage(
                clusterNodeId.getNodeId(),
                ClusterToolSyncMessage.ACTION_REGISTER,
                toolId, null, null);
        return publish(msg);
    }

    /**
     * Publishes a tool unregistration notification.
     *
     * @param toolName the name of the tool that was removed
     * @return a {@link Mono} that completes when the message is published (or swallowed on error)
     */
    public Mono<Void> publishUnregister(String toolName) {
        ClusterToolSyncMessage msg = new ClusterToolSyncMessage(
                clusterNodeId.getNodeId(),
                ClusterToolSyncMessage.ACTION_UNREGISTER,
                null, toolName, null);
        return publish(msg);
    }

    /**
     * Publishes a tool re-registration notification (update with possible rename).
     *
     * @param toolId      the database ID of the updated tool
     * @param oldToolName the previous name of the tool
     * @return a {@link Mono} that completes when the message is published (or swallowed on error)
     */
    public Mono<Void> publishReregister(Long toolId, String oldToolName) {
        ClusterToolSyncMessage msg = new ClusterToolSyncMessage(
                clusterNodeId.getNodeId(),
                ClusterToolSyncMessage.ACTION_REREGISTER,
                toolId, null, oldToolName);
        return publish(msg);
    }

    private Mono<Void> publish(ClusterToolSyncMessage msg) {
        try {
            String json = objectMapper.writeValueAsString(msg);
            return redisTemplate.convertAndSend(ClusterToolSyncMessage.CHANNEL, json)
                    .onErrorResume(e -> {
                        log.error("Failed to publish cluster sync message (action={}): {}",
                                msg.action(), e.getMessage(), e);
                        return Mono.empty();
                    })
                    .then();
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize cluster sync message (action={}): {}",
                    msg.action(), e.getMessage(), e);
            return Mono.empty();
        }
    }
}
