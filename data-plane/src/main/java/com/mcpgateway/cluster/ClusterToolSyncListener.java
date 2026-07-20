package com.mcpgateway.cluster;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.mcp.tool.McpToolRegistrationService;
import com.mcpgateway.repository.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;

/**
 * Subscribes to the Redis Pub/Sub channel for cluster tool sync messages and
 * applies the received changes to the local MCP Server.
 * <p>
 * Messages originating from this node (identified by {@link ClusterNodeId})
 * are ignored to prevent notification loops.
 * <p>
 * The listener calls the <em>local</em> methods on
 * {@link McpToolRegistrationService} (e.g. {@code registerToolLocally}) rather
 * than the cluster-aware methods (e.g. {@code registerTool}), so that it does
 * not re-publish a Redis notification and cause a loop.
 */
@Component
public class ClusterToolSyncListener implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(ClusterToolSyncListener.class);

    private final McpToolRegistrationService registrationService;
    private final ToolRepository toolRepository;
    private final ClusterNodeId clusterNodeId;
    private final ObjectMapper objectMapper;
    private final ReactiveRedisMessageListenerContainer listenerContainer;
    private final Disposable subscription;

    /**
     * Constructs the listener and immediately subscribes to the Redis channel.
     *
     * @param connectionFactory   the reactive Redis connection factory
     * @param registrationService the local tool registration service (for applying changes locally)
     * @param toolRepository       the reactive tool repository (for looking up tool details by ID)
     * @param clusterNodeId        the unique node ID (for filtering self-messages)
     * @param objectMapper         the Jackson mapper for JSON deserialization
     */
    public ClusterToolSyncListener(
            ReactiveRedisConnectionFactory connectionFactory,
            McpToolRegistrationService registrationService,
            ToolRepository toolRepository,
            ClusterNodeId clusterNodeId,
            ObjectMapper objectMapper) {
        this.registrationService = registrationService;
        this.toolRepository = toolRepository;
        this.clusterNodeId = clusterNodeId;
        this.objectMapper = objectMapper;

        this.listenerContainer = new ReactiveRedisMessageListenerContainer(connectionFactory);

        this.subscription = listenerContainer
                .receive(ChannelTopic.of(ClusterToolSyncMessage.CHANNEL))
                .flatMap(this::handleMessage)
                .onErrorContinue((e, o) ->
                        log.error("Error processing cluster sync message", e))
                .subscribe();

        log.info("ClusterToolSyncListener subscribed to channel '{}' on node {}",
                ClusterToolSyncMessage.CHANNEL, clusterNodeId.getNodeId());
    }

    /**
     * Deserialises a Redis message and dispatches it to the appropriate
     * local registration method.
     *
     * @param redisMessage the raw Redis Pub/Sub message
     * @return a {@link Mono} that completes when the local sync is done
     */
    private Mono<Void> handleMessage(ReactiveSubscription.Message<String, String> redisMessage) {
        final ClusterToolSyncMessage msg;
        try {
            msg = objectMapper.readValue(redisMessage.getMessage(), ClusterToolSyncMessage.class);
        } catch (Exception e) {
            log.error("Failed to deserialize cluster sync message: {}", e.getMessage(), e);
            return Mono.empty();
        }

        // Ignore messages from this node to prevent loops
        if (clusterNodeId.getNodeId().equals(msg.nodeId())) {
            return Mono.empty();
        }

        log.info("Received cluster sync: action={}, toolId={}, toolName={}, oldToolName={}",
                msg.action(), msg.toolId(), msg.toolName(), msg.oldToolName());

        return switch (msg.action()) {
            case ClusterToolSyncMessage.ACTION_REGISTER ->
                    toolRepository.findById(msg.toolId())
                            .flatMap(registrationService::registerToolLocally)
                            .switchIfEmpty(Mono.<Void>empty().doOnSuccess(v ->
                                    log.warn("Cluster sync REGISTER: tool not found in DB, id={}", msg.toolId())))
                            .then();
            case ClusterToolSyncMessage.ACTION_UNREGISTER ->
                    registrationService.unregisterToolLocally(msg.toolName());
            case ClusterToolSyncMessage.ACTION_REREGISTER ->
                    toolRepository.findById(msg.toolId())
                            .flatMap(tool -> registrationService.reregisterToolLocally(tool, msg.oldToolName()))
                            .switchIfEmpty(Mono.<Void>empty().doOnSuccess(v ->
                                    log.warn("Cluster sync REREGISTER: tool not found in DB, id={}", msg.toolId())))
                            .then();
            default -> {
                log.warn("Unknown cluster sync action: {}", msg.action());
                yield Mono.empty();
            }
        };
    }

    @Override
    public void destroy() {
        if (subscription != null && !subscription.isDisposed()) {
            subscription.dispose();
            log.info("ClusterToolSyncListener subscription disposed");
        }
        if (listenerContainer != null) {
            listenerContainer.destroyLater().subscribe(
                    v -> {},
                    e -> log.warn("Error destroying listener container", e));
        }
    }
}
