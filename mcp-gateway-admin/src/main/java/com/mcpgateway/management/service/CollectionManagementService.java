package com.mcpgateway.management.service;

import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.common.exception.ConflictException;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.common.exception.ValidationException;
import com.mcpgateway.common.port.ToolRegistrationPort;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolCollection;
import com.mcpgateway.entity.ToolCollectionMapping;
import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.management.dto.CollectionToolDto;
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

    /**
     * 分页查询工具集合列表，搜索条件均为可选。
     *
     * @param current   页码（从 1 开始）
     * @param size      页大小
     * @param name      集合名模糊匹配，可选
     * @param namespace 命名空间模糊匹配，可选
     * @param status    状态精确匹配，可选
     * @return 分页结果
     */
    public Mono<PageResult<CollectionDto>> listPage(long current, long size,
                                                    String name, String namespace, String status) {
        long safeCurrent = PageQuerySupport.sanitizeCurrent(current);
        long safeSize = PageQuerySupport.sanitizeSize(size);
        String nameFilter = PageQuerySupport.normalize(name);
        String namespaceFilter = PageQuerySupport.normalize(namespace);
        String statusFilter = PageQuerySupport.normalize(status);

        Mono<List<CollectionDto>> recordsMono = toolCollectionRepository
                .findPage(nameFilter, namespaceFilter, statusFilter,
                        safeSize, PageQuerySupport.offset(safeCurrent, safeSize))
                .map(this::toDto)
                .collectList();
        Mono<Long> totalMono = toolCollectionRepository
                .countByFilters(nameFilter, namespaceFilter, statusFilter);
        return Mono.zip(recordsMono, totalMono)
                .map(tuple -> new PageResult<>(tuple.getT1(), safeCurrent, safeSize, tuple.getT2()));
    }

    public Mono<CollectionDto> create(CollectionCreateRequestDto request) {
        if (isInvalidStatus(request.status())) {
            return Mono.error(new ValidationException(
                    "Invalid status: " + request.status() + ". Must be ACTIVE or INACTIVE"));
        }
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
                    collection.setStatus(hasStatus(request.status()) ? request.status() : "ACTIVE");
                    collection.setCreatedAt(LocalDateTime.now());
                    return toolCollectionRepository.save(collection).map(this::toDto);
                });
    }

    public Mono<CollectionDto> update(Long id, CollectionCreateRequestDto request) {
        if (isInvalidStatus(request.status())) {
            return Mono.error(new ValidationException(
                    "Invalid status: " + request.status() + ". Must be ACTIVE or INACTIVE"));
        }
        return toolCollectionRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Collection not found: " + id)))
                .flatMap(collection -> {
                    collection.setName(request.name());
                    collection.setDescription(request.description());
                    if (hasStatus(request.status())) {
                        collection.setStatus(request.status());
                    }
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

    /**
     * 查询指定集合下关联的全部工具，供前端弹框展示使用。
     *
     * <p>集合不存在时返回 {@link ResourceNotFoundException}；无关联工具时返回空列表。
     *
     * @param id 集合 ID
     * @return 集合下的工具精简视图列表
     */
    public Flux<CollectionToolDto> listToolsByCollectionId(Long id) {
        return toolCollectionRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Collection not found: " + id)))
                .flatMapMany(collection -> toolCollectionMappingRepository.findByCollectionId(id)
                        .map(ToolCollectionMapping::getToolId)
                        .collectList()
                        .flatMapMany(toolIds -> toolIds.isEmpty()
                                ? Flux.empty()
                                : toolRepository.findAllById(toolIds))
                        .map(this::toCollectionToolDto));
    }

    private CollectionToolDto toCollectionToolDto(Tool tool) {
        return new CollectionToolDto(
                tool.getId(),
                tool.getName(),
                tool.getDisplayName(),
                tool.getDescription(),
                tool.getProtocol(),
                tool.getStatus());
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

    /**
     * 判断请求是否显式提供了 status（非 null 且非空串）。
     */
    private boolean hasStatus(String status) {
        return status != null && !status.isEmpty();
    }

    /**
     * 校验 status 取值：为空视为未提供（合法），非空时仅允许 ACTIVE/INACTIVE。
     */
    private boolean isInvalidStatus(String status) {
        return hasStatus(status) && !"ACTIVE".equals(status) && !"INACTIVE".equals(status);
    }
}
