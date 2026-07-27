package com.mcpgateway.tool;

import com.mcpgateway.common.port.ToolRegistrationPort;
import com.mcpgateway.common.port.ToolServerPort;
import com.mcpgateway.common.protocol.ToolDefinition;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.repository.ToolCollectionMappingRepository;
import com.mcpgateway.repository.ToolRepository;
import com.mcpgateway.sync.ClusterToolSyncPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dynamically registers and unregisters tools on the MCP Server at runtime.
 * <p>
 * Unlike {@link DatabaseToolSpecificationProvider}, which loads all ACTIVE tools
 * once at startup, this service allows the management layer
 * ({@link com.mcpgateway.management.service.ToolManagementService}) to keep the
 * MCP Server's tool list in sync with database changes in real time.
 * <p>
 * All methods are fully reactive and never block. Registration failures are
 * caught and logged so that database operations are never rolled back due to
 * an MCP registration issue.
 * <p>
 * SDK decoupling: this class no longer imports {@code io.modelcontextprotocol}.
 * All MCP Server interactions go through {@link ToolServerPort}, and call
 * handlers are created by {@link ToolCallHandlerFactory}.
 */
@Service
public class McpToolRegistrationService implements ToolRegistrationPort {

    private static final Logger log = LoggerFactory.getLogger(McpToolRegistrationService.class);

    private static final String FALLBACK_SCHEMA = "{\"type\":\"object\",\"properties\":{}}";

    private final ToolServerPort toolServerPort;
    private final ToolCallHandlerFactory handlerFactory;
    private final ToolDefinitionBuilder toolDefinitionBuilder;
    private final ToolRepository toolRepository;
    private final ToolCollectionMappingRepository mappingRepository;
    private final ClusterToolSyncPublisher clusterPublisher;

    /**
     * Constructs the registration service.
     *
     * @param toolServerPort        the MCP server port (SDK-backed adapter)
     * @param handlerFactory        creates domain-level call handlers
     * @param toolDefinitionBuilder builds JSON Schemas from parameter mappings
     * @param toolRepository        the reactive tool repository
     * @param mappingRepository     the tool-collection mapping repository (many-to-many)
     * @param clusterPublisher      the Redis Pub/Sub publisher for cluster sync
     */
    public McpToolRegistrationService(
            ToolServerPort toolServerPort,
            ToolCallHandlerFactory handlerFactory,
            ToolDefinitionBuilder toolDefinitionBuilder,
            ToolRepository toolRepository,
            ToolCollectionMappingRepository mappingRepository,
            ClusterToolSyncPublisher clusterPublisher) {
        this.toolServerPort = toolServerPort;
        this.handlerFactory = handlerFactory;
        this.toolDefinitionBuilder = toolDefinitionBuilder;
        this.toolRepository = toolRepository;
        this.mappingRepository = mappingRepository;
        this.clusterPublisher = clusterPublisher;
    }

    /**
     * Registers a single tool on the MCP Server and notifies connected clients
     * that the tool list has changed.
     * <p>
     * The method is fully reactive: the tool's collection IDs are loaded
     * asynchronously (many-to-many mapping), the JSON schema is built, a domain
     * {@link ToolDefinition} is constructed, and the tool is added via
     * {@link ToolServerPort} without blocking.
     * Any error during registration is caught and logged so that callers can
     * safely chain this operation after a database save.
     *
     * @param tool the tool entity to register (must have a valid id for schema lookup)
     * @return a {@link Mono} that completes when registration and notification are done;
     *         errors are swallowed and logged
     */
    public Mono<Void> registerToolLocally(Tool tool) {
        return mappingRepository.findCollectionIdsByToolId(tool.getId())
                .collect(Collectors.toSet())
                .defaultIfEmpty(Set.of())
                .doOnNext(tool::setCollectionIds)
                .then(toolDefinitionBuilder.buildJsonSchema(tool.getId())
                        .defaultIfEmpty(FALLBACK_SCHEMA)
                        .onErrorResume(e -> {
                            log.warn("Failed to build JSON schema for tool '{}': {}",
                                    tool.getName(), e.getMessage());
                            return Mono.just(FALLBACK_SCHEMA);
                        })
                        .flatMap(schemaJson -> {
                            ToolDefinition toolDef = new ToolDefinition(
                                    tool.getName(), tool.getDescription(), schemaJson);
                            return toolServerPort.addTool(toolDef, handlerFactory.create(tool))
                                    .then(toolServerPort.notifyToolsListChanged());
                        })
                        .doOnSuccess(v -> log.info(
                                "Dynamically registered MCP tool '{}' (protocol={}, id={})",
                                tool.getName(), tool.getProtocol(), tool.getId()))
                        .onErrorResume(e -> {
                            log.error("Failed to dynamically register tool '{}': {}",
                                    tool.getName(), e.getMessage(), e);
                            return Mono.empty();
                        }));
    }

    /**
     * Removes a tool from the MCP Server and notifies connected clients.
     * <p>
     * {@code removeTool} silently ignores non-existent tool names,
     * so this method is safe to call even if the tool was never registered.
     *
     * @param toolName the name of the tool to remove
     * @return a {@link Mono} that completes when removal and notification are done;
     *         errors are swallowed and logged
     */
    public Mono<Void> unregisterToolLocally(String toolName) {
        return toolServerPort.removeTool(toolName)
                .then(toolServerPort.notifyToolsListChanged())
                .doOnSuccess(v -> log.info(
                        "Dynamically unregistered MCP tool '{}'", toolName))
                .onErrorResume(e -> {
                    log.error("Failed to dynamically unregister tool '{}': {}",
                            toolName, e.getMessage(), e);
                    return Mono.empty();
                });
    }

    /**
     * Atomically updates a tool's registration by first removing the old tool
     * (by its previous name) and then registering the updated tool.
     * <p>
     * If the tool name has not changed, the old name and new name are the same;
     * the removal is still safe (silently ignored if not registered) and the
     * new registration follows immediately.
     *
     * @param tool        the updated tool entity
     * @param oldToolName the tool's previous name (may equal {@code tool.getName()})
     * @return a {@link Mono} that completes when re-registration is done;
     *         errors are swallowed and logged
     */
    public Mono<Void> reregisterToolLocally(Tool tool, String oldToolName) {
        return unregisterToolLocally(oldToolName)
                .then(registerToolLocally(tool));
    }

    // ------------------------------------------------------------------
    //  Cluster-aware methods (local operation + Redis Pub/Sub notification)
    // ------------------------------------------------------------------

    /**
     * Registers a tool locally and publishes a REGISTER notification to
     * other nodes via Redis Pub/Sub.
     * <p>
     * This is the method called by {@link com.mcpgateway.management.service.ToolManagementService}
     * after persisting a new tool.
     *
     * @param tool the tool entity to register
     * @return a {@link Mono} that completes when local registration and
     *         Redis notification are done
     */
    @Override
    public Mono<Void> registerTool(Tool tool) {
        return registerToolLocally(tool)
                .then(clusterPublisher.publishRegister(tool.getId()));
    }

    /**
     * Removes a tool locally and publishes an UNREGISTER notification to
     * other nodes via Redis Pub/Sub.
     *
     * @param toolName the name of the tool to remove
     * @return a {@link Mono} that completes when local removal and
     *         Redis notification are done
     */
    @Override
    public Mono<Void> unregisterTool(String toolName) {
        return unregisterToolLocally(toolName)
                .then(clusterPublisher.publishUnregister(toolName));
    }

    /**
     * Re-registers a tool locally and publishes a REREGISTER notification
     * to other nodes via Redis Pub/Sub.
     *
     * @param tool        the updated tool entity
     * @param oldToolName the tool's previous name
     * @return a {@link Mono} that completes when local re-registration and
     *         Redis notification are done
     */
    @Override
    public Mono<Void> reregisterTool(Tool tool, String oldToolName) {
        return reregisterToolLocally(tool, oldToolName)
                .then(clusterPublisher.publishReregister(tool.getId(), oldToolName));
    }
}
