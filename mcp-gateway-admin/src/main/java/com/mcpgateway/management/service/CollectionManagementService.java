package com.mcpgateway.management.service;

import com.mcpgateway.common.exception.ConflictException;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.common.port.ToolRegistrationPort;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolCollection;
import com.mcpgateway.entity.ToolCollectionMapping;
import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.repository.ToolCollectionMappingRepository;
import com.mcpgateway.repository.ToolCollectionRepository;
import com.mcpgateway.repository.ToolRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CollectionManagementService {

    private final ToolCollectionRepository toolCollectionRepository;
    private final ToolCollectionMappingRepository toolCollectionMappingRepository;
    private final ToolRepository toolRepository;
    private final ToolRegistrationPort toolRegistrationService;

    public CollectionManagementService(ToolCollectionRepository toolCollectionRepository,
                                       ToolCollectionMappingRepository toolCollectionMappingRepository,
                                       ToolRepository toolRepository,
                                       ToolRegistrationPort toolRegistrationService) {
        this.toolCollectionRepository = toolCollectionRepository;
        this.toolCollectionMappingRepository = toolCollectionMappingRepository;
        this.toolRepository = toolRepository;
        this.toolRegistrationService = toolRegistrationService;
    }

    public Flux<CollectionDto> listAll() {
        return toolCollectionRepository.findAll().map(this::toDto);
    }

    public Mono<CollectionDto> create(CollectionCreateRequestDto request) {
        return toolCollectionRepository.findByNamespace(request.namespace())
                .hasElement()
                .flatMap(exists -> {
                    if (exists) {
                        return Mono.error(new ConflictException(
                                "Collection with namespace already exists: " + request.namespace()));
                    }
                    ToolCollection collection = new ToolCollection();
                    collection.setName(request.name());
                    collection.setDescription(request.description());
                    collection.setNamespace(request.namespace());
                    collection.setStatus("ACTIVE");
                    collection.setCreatedAt(LocalDateTime.now());
                    return toolCollectionRepository.save(collection).map(this::toDto);
                });
    }

    public Mono<CollectionDto> update(Long id, CollectionCreateRequestDto request) {
        return toolCollectionRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Collection not found: " + id)))
                .flatMap(collection -> {
                    collection.setName(request.name());
                    collection.setDescription(request.description());
                    collection.setUpdatedAt(LocalDateTime.now());
                    return toolCollectionRepository.save(collection).map(this::toDto);
                });
    }

    public Mono<Void> delete(Long id) {
        return toolCollectionRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Collection not found: " + id)))
                .flatMap(collection ->
                        toolCollectionMappingRepository.findByCollectionId(id)
                                .map(ToolCollectionMapping::getToolId)
                                .collectList()
                                .flatMap(toolIds ->
                                        toolCollectionRepository.deleteById(id)
                                                .then(refreshAffectedTools(toolIds))));
    }

    /**
     * 集合删除后，受影响的工具需重新注册以刷新其闭包内的 collectionIds。
     *
     * <p>中间表映射由数据库 CASCADE 自动清理，此处仅负责重新加载 Tool 实体
     * 并触发 {@link ToolRegistrationPort#reregisterTool}，使工具注册表中的
     * collectionIds 快照与最新的多对多关系保持一致。
     *
     * @param toolIds 受影响的工具 ID 列表
     * @return 完成信号
     */
    private Mono<Void> refreshAffectedTools(List<Long> toolIds) {
        if (toolIds == null || toolIds.isEmpty()) {
            return Mono.empty();
        }
        return Flux.fromIterable(toolIds)
                .flatMap(toolId -> toolRepository.findById(toolId)
                        .flatMap(tool -> toolRegistrationService.reregisterTool(tool, tool.getName())))
                .then();
    }

    private CollectionDto toDto(ToolCollection collection) {
        return new CollectionDto(
                collection.getId(),
                collection.getName(),
                collection.getDescription(),
                collection.getNamespace(),
                collection.getStatus(),
                collection.getCreatedAt(),
                collection.getUpdatedAt()
        );
    }
}
