package com.mcpgateway.management.service;

import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.common.exception.ConflictException;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.common.exception.ValidationException;
import com.mcpgateway.common.util.CryptoUtils;
import com.mcpgateway.common.port.ToolRegistrationPort;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolCollectionMapping;
import com.mcpgateway.entity.ToolHttp;
import com.mcpgateway.entity.ToolMcpNative;
import com.mcpgateway.entity.ToolParamMapping;
import com.mcpgateway.management.dto.ParamMappingDto;
import com.mcpgateway.management.dto.ToolCreateRequestDto;
import com.mcpgateway.management.dto.ToolDto;
import com.mcpgateway.repository.ToolCollectionMappingRepository;
import com.mcpgateway.repository.ToolCollectionRepository;
import com.mcpgateway.repository.ToolHttpRepository;
import com.mcpgateway.repository.ToolMcpNativeRepository;
import com.mcpgateway.repository.ToolOutputMappingRepository;
import com.mcpgateway.repository.ToolParamMappingRepository;
import com.mcpgateway.repository.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Service
public class ToolManagementService {

    private static final Logger log = LoggerFactory.getLogger(ToolManagementService.class);

    private final ToolRepository toolRepository;
    private final ToolHttpRepository toolHttpRepository;
    private final ToolMcpNativeRepository toolMcpNativeRepository;
    private final ToolParamMappingRepository toolParamMappingRepository;
    private final ToolOutputMappingRepository toolOutputMappingRepository;
    private final ToolCollectionMappingRepository toolCollectionMappingRepository;
    private final CryptoUtils cryptoUtils;
    private final ToolRegistrationPort toolRegistrationService;

    public ToolManagementService(ToolRepository toolRepository,
                                ToolHttpRepository toolHttpRepository,
                                ToolMcpNativeRepository toolMcpNativeRepository,
                                ToolParamMappingRepository toolParamMappingRepository,
                                ToolOutputMappingRepository toolOutputMappingRepository,
                                ToolCollectionMappingRepository toolCollectionMappingRepository,
                                CryptoUtils cryptoUtils,
                                ToolRegistrationPort toolRegistrationService) {
        this.toolRepository = toolRepository;
        this.toolHttpRepository = toolHttpRepository;
        this.toolMcpNativeRepository = toolMcpNativeRepository;
        this.toolParamMappingRepository = toolParamMappingRepository;
        this.toolOutputMappingRepository = toolOutputMappingRepository;
        this.toolCollectionMappingRepository = toolCollectionMappingRepository;
        this.cryptoUtils = cryptoUtils;
        this.toolRegistrationService = toolRegistrationService;
    }

    public Flux<ToolDto> listAll() {
        return toolCollectionMappingRepository.findAll()
                .collectMultimap(ToolCollectionMapping::getToolId, ToolCollectionMapping::getCollectionId)
                .flatMapMany(mappingByToolId ->
                        toolRepository.findAll().flatMapSequential(tool ->
                                enrichTool(tool, toCollectionIdList(mappingByToolId.get(tool.getId())))));
    }

    /**
     * 分页查询工具列表，搜索条件均为可选。当页工具的集合关联通过
     * {@code findByToolIdIn} 批量加载后聚合，避免 N+1 查询。
     *
     * @param current  页码（从 1 开始）
     * @param size     页大小
     * @param name     工具名模糊匹配，可选
     * @param protocol 协议精确匹配，可选
     * @param status   状态精确匹配，可选
     * @return 分页结果
     */
    public Mono<PageResult<ToolDto>> listPage(long current, long size,
                                              String name, String protocol, String status) {
        long safeCurrent = PageQuerySupport.sanitizeCurrent(current);
        long safeSize = PageQuerySupport.sanitizeSize(size);
        String nameFilter = PageQuerySupport.normalize(name);
        String protocolFilter = PageQuerySupport.normalize(protocol);
        String statusFilter = PageQuerySupport.normalize(status);

        Mono<List<ToolDto>> recordsMono = toolRepository
                .findPage(nameFilter, protocolFilter, statusFilter,
                        safeSize, PageQuerySupport.offset(safeCurrent, safeSize))
                .collectList()
                .flatMap(this::enrichToolsWithCollections);
        Mono<Long> totalMono = toolRepository.countByFilters(nameFilter, protocolFilter, statusFilter);
        return Mono.zip(recordsMono, totalMono)
                .map(tuple -> new PageResult<>(tuple.getT1(), safeCurrent, safeSize, tuple.getT2()));
    }

    /**
     * 对当页工具批量加载集合映射并装配 DTO，保持页内顺序。
     */
    private Mono<List<ToolDto>> enrichToolsWithCollections(List<Tool> tools) {
        if (tools.isEmpty()) {
            return Mono.just(Collections.emptyList());
        }
        List<Long> toolIds = tools.stream().map(Tool::getId).toList();
        return toolCollectionMappingRepository.findByToolIdIn(toolIds)
                .collectMultimap(ToolCollectionMapping::getToolId, ToolCollectionMapping::getCollectionId)
                .flatMap(mappingByToolId -> Flux.fromIterable(tools)
                        .flatMapSequential(tool ->
                                enrichTool(tool, toCollectionIdList(mappingByToolId.get(tool.getId()))))
                        .collectList());
    }

    public Mono<ToolDto> create(ToolCreateRequestDto request) {
        if (!"HTTP".equals(request.protocol()) && !"MCP_NATIVE".equals(request.protocol())) {
            return Mono.error(new ValidationException(
                    "Invalid protocol: " + request.protocol() + ". Must be HTTP or MCP_NATIVE"));
        }
        if (isInvalidStatus(request.status())) {
            return Mono.error(new ValidationException(
                    "Invalid status: " + request.status() + ". Must be ACTIVE or INACTIVE"));
        }
        if (request.collectionIds() == null || request.collectionIds().isEmpty()) {
            return Mono.error(new ValidationException("At least one collectionId is required"));
        }
    
        return toolRepository.findByName(request.name())
                .hasElement()
                .flatMap(nameExists -> {
                    if (nameExists) {
                        return Mono.error(new ConflictException(
                                "Tool name already exists: " + request.name()));
                    }
                    Tool tool = new Tool();
                    tool.setName(request.name());
                    tool.setDisplayName(request.displayName());
                    // description 在 DB 为 NOT NULL 且无默认值，前端表单为可选，此处兜底为空串
                    tool.setDescription(request.description() != null ? request.description() : "");
                    tool.setProtocol(request.protocol());
                    tool.setStatus(hasStatus(request.status()) ? request.status() : "ACTIVE");
                    tool.setTimeoutMs(request.timeoutMs() != null ? request.timeoutMs() : 10000);
                    tool.setRetryCount(request.retryCount() != null ? request.retryCount() : 2);
                    tool.setCircuitBreakerEnabled(
                            Boolean.TRUE.equals(request.circuitBreakerEnabled()));
                    tool.setCreatedAt(LocalDateTime.now());
                    return toolRepository.save(tool);
                })
                .flatMap(savedTool -> {
                    Mono<?> extensionMono = createExtension(savedTool.getId(), request);
                    Mono<?> paramMappingsMono = createParamMappings(savedTool.getId(), request.paramMappings());
                    Mono<Void> collectionMappingsMono =
                            replaceToolCollectionMappings(savedTool.getId(), request.collectionIds());
                    return Mono.when(extensionMono, paramMappingsMono, collectionMappingsMono)
                            .then(toolRegistrationService.registerTool(savedTool))
                            .then(enrichTool(savedTool, request.collectionIds()));
                });
    }

    public Mono<ToolDto> update(Long id, ToolCreateRequestDto request) {
        if (isInvalidStatus(request.status())) {
            return Mono.error(new ValidationException(
                    "Invalid status: " + request.status() + ". Must be ACTIVE or INACTIVE"));
        }
        if (request.collectionIds() == null || request.collectionIds().isEmpty()) {
            return Mono.error(new ValidationException("At least one collectionId is required"));
        }
        return toolRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Tool not found: " + id)))
                .flatMap(existingTool -> {
                    String oldToolName = existingTool.getName();
                    existingTool.setName(request.name());
                    existingTool.setDisplayName(request.displayName());
                    // 与 create 保持一致：description 为 null 时兜底为空串，避免 NOT NULL 约束报错
                    existingTool.setDescription(request.description() != null ? request.description() : "");
                    existingTool.setProtocol(request.protocol());
                    if (hasStatus(request.status())) {
                        existingTool.setStatus(request.status());
                    }
                    existingTool.setTimeoutMs(request.timeoutMs() != null ? request.timeoutMs() : 10000);
                    existingTool.setRetryCount(request.retryCount() != null ? request.retryCount() : 2);
                    existingTool.setCircuitBreakerEnabled(
                            Boolean.TRUE.equals(request.circuitBreakerEnabled()));
                    existingTool.setUpdatedAt(LocalDateTime.now());

                    Mono<Void> deleteHttp = toolHttpRepository.deleteByToolId(id);
                    Mono<Void> deleteMcpNative = toolMcpNativeRepository.deleteByToolId(id);
                    Mono<Void> deleteParams = toolParamMappingRepository.deleteByToolId(id);

                    return Mono.when(deleteHttp, deleteMcpNative, deleteParams)
                            .then(toolRepository.save(existingTool))
                            .flatMap(savedTool -> {
                                Mono<?> extensionMono = createExtension(savedTool.getId(), request);
                                Mono<?> paramMappingsMono = createParamMappings(
                                        savedTool.getId(), request.paramMappings());
                                Mono<Void> collectionMappingsMono =
                                        replaceToolCollectionMappings(savedTool.getId(), request.collectionIds());
                                return Mono.when(extensionMono, paramMappingsMono, collectionMappingsMono)
                                        .then(toolRegistrationService.reregisterTool(savedTool, oldToolName))
                                        .then(enrichTool(savedTool, request.collectionIds()));
                            });
                });
    }

    public Mono<Void> delete(Long id) {
        return toolRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Tool not found: " + id)))
                .flatMap(tool -> {
                    String toolName = tool.getName();
                    return Mono.when(
                            toolHttpRepository.deleteByToolId(id),
                            toolMcpNativeRepository.deleteByToolId(id),
                            toolParamMappingRepository.deleteByToolId(id),
                            toolOutputMappingRepository.deleteByToolId(id),
                            toolCollectionMappingRepository.deleteByToolId(id)
                    ).then(toolRepository.deleteById(id))
                     .then(toolRegistrationService.unregisterTool(toolName));
                });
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

    private Mono<ToolDto> enrichTool(Tool tool, List<Long> collectionIds) {
        List<Long> safeCollectionIds = collectionIds == null ? Collections.emptyList() : collectionIds;
        tool.setCollectionIds(new HashSet<>(safeCollectionIds));

        Mono<List<ParamMappingDto>> paramMappingsMono = toolParamMappingRepository.findByToolId(tool.getId())
                .map(this::toParamMappingDto)
                .collectList()
                .defaultIfEmpty(Collections.emptyList());

        if ("HTTP".equals(tool.getProtocol())) {
            return paramMappingsMono.flatMap(params ->
                    toolHttpRepository.findByToolId(tool.getId())
                            .map(http -> toToolDto(tool, http, null, params, safeCollectionIds))
                            .defaultIfEmpty(toToolDto(tool, null, null, params, safeCollectionIds)));
        } else if ("MCP_NATIVE".equals(tool.getProtocol())) {
            return paramMappingsMono.flatMap(params ->
                    toolMcpNativeRepository.findByToolId(tool.getId())
                            .map(mcp -> toToolDto(tool, null, mcp, params, safeCollectionIds))
                            .defaultIfEmpty(toToolDto(tool, null, null, params, safeCollectionIds)));
        } else {
            return paramMappingsMono.map(params -> toToolDto(tool, null, null, params, safeCollectionIds));
        }
    }

    /**
     * 将 {@code collectMultimap} 产生的 {@link Collection} 转为 {@link List}，
     * {@code null} 时返回空列表，便于填充 DTO 字段。
     */
    private List<Long> toCollectionIdList(Collection<Long> collectionIds) {
        return collectionIds == null ? Collections.emptyList() : new ArrayList<>(collectionIds);
    }

    private Mono<?> createExtension(Long toolId, ToolCreateRequestDto request) {
        if ("HTTP".equals(request.protocol())) {
            ToolHttp http = new ToolHttp();
            http.setToolId(toolId);
            http.setEndpoint(request.endpoint());
            http.setHttpMethod(request.httpMethod());
            http.setBackendAuthType(request.backendAuthType() != null ? request.backendAuthType() : "NONE");
            if (request.backendAuthConfig() != null && !request.backendAuthConfig().isEmpty()) {
                http.setBackendAuthConfig(cryptoUtils.encrypt(request.backendAuthConfig()));
            }
            return toolHttpRepository.save(http);
        } else if ("MCP_NATIVE".equals(request.protocol())) {
            ToolMcpNative mcpNative = new ToolMcpNative();
            mcpNative.setToolId(toolId);
            // endpoint/transport/upstream_tool_name 在 DB 为 NOT NULL 且无默认值，
            // 而前端表单对 MCP_NATIVE 协议未强制必填，兜底为空串避免 SQL 报错
            mcpNative.setEndpoint(request.endpoint() != null ? request.endpoint() : "");
            mcpNative.setTransport(request.transport() != null ? request.transport() : "");
            mcpNative.setUpstreamToolName(
                    request.upstreamToolName() != null ? request.upstreamToolName() : "");
            mcpNative.setBackendAuthType(request.backendAuthType() != null ? request.backendAuthType() : "NONE");
            if (request.backendAuthConfig() != null && !request.backendAuthConfig().isEmpty()) {
                mcpNative.setBackendAuthConfig(cryptoUtils.encrypt(request.backendAuthConfig()));
            }
            return toolMcpNativeRepository.save(mcpNative);
        } else {
            return Mono.empty();
        }
    }

    private Mono<?> createParamMappings(Long toolId, List<ParamMappingDto> paramMappings) {
        if (paramMappings == null || paramMappings.isEmpty()) {
            return Mono.empty();
        }
        return Flux.fromIterable(paramMappings)
                .map(pm -> {
                    ToolParamMapping mapping = new ToolParamMapping();
                    mapping.setToolId(toolId);
                    mapping.setMcpParamName(pm.mcpParamName());
                    // backend_param_name/param_type 在 DB 为 NOT NULL 且无默认值，兜底防御
                    mapping.setBackendParamName(
                            pm.backendParamName() != null ? pm.backendParamName() : pm.mcpParamName());
                    mapping.setParamType(pm.paramType() != null ? pm.paramType() : "string");
                    mapping.setParamDescription(pm.paramDescription());
                    mapping.setParamConstraints(pm.paramConstraints());
                    mapping.setParamLocation(pm.paramLocation());
                    mapping.setRequired(Boolean.TRUE.equals(pm.required()));
                    mapping.setDefaultValue(pm.defaultValue());
                    return mapping;
                })
                .flatMap(toolParamMappingRepository::save)
                .then();
    }

    /**
     * 全量替换指定工具的集合关联：先清除既有映射，再按新的集合 ID 列表重建。
     *
     * <p>与 {@link #createExtension}、{@link #createParamMappings} 的扩展表
     * 管理模式保持一致，确保 tool-collection 多对多关系在创建/更新时正确维护。
     *
     * @param toolId        目标工具 ID
     * @param collectionIds 新的集合 ID 列表，{@code null} 视为空列表
     * @return 完成信号
     */
    private Mono<Void> replaceToolCollectionMappings(Long toolId, List<Long> collectionIds) {
        return toolCollectionMappingRepository.deleteByToolId(toolId)
                .thenMany(Flux.fromIterable(collectionIds == null ? List.of() : collectionIds)
                        .flatMap(cid -> {
                            ToolCollectionMapping mapping = new ToolCollectionMapping();
                            mapping.setToolId(toolId);
                            mapping.setCollectionId(cid);
                            mapping.setCreatedAt(LocalDateTime.now());
                            return toolCollectionMappingRepository.save(mapping);
                        }))
                .then();
    }

    private ToolDto toToolDto(Tool tool, ToolHttp http, ToolMcpNative mcpNative,
                              List<ParamMappingDto> paramMappings, List<Long> collectionIds) {
        return new ToolDto(
                tool.getId(),
                collectionIds,
                tool.getName(),
                tool.getDisplayName(),
                tool.getDescription(),
                tool.getProtocol(),
                tool.getStatus(),
                tool.getTimeoutMs(),
                tool.getRetryCount(),
                tool.getCircuitBreakerEnabled(),
                http != null ? http.getEndpoint() : null,
                http != null ? http.getHttpMethod() : null,
                http != null ? http.getBackendAuthType()
                        : (mcpNative != null ? mcpNative.getBackendAuthType() : null),
                mcpNative != null ? mcpNative.getTransport() : null,
                mcpNative != null ? mcpNative.getUpstreamToolName() : null,
                paramMappings,
                tool.getCreatedAt(),
                tool.getUpdatedAt()
        );
    }

    private ParamMappingDto toParamMappingDto(ToolParamMapping mapping) {
        return new ParamMappingDto(
                mapping.getMcpParamName(),
                mapping.getBackendParamName(),
                mapping.getParamType(),
                mapping.getParamDescription(),
                mapping.getParamConstraints(),
                mapping.getParamLocation(),
                mapping.getRequired(),
                mapping.getDefaultValue()
        );
    }
}
