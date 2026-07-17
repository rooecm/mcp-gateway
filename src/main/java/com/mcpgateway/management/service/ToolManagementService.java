package com.mcpgateway.management.service;

import com.mcpgateway.common.exception.ConflictException;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.common.exception.ValidationException;
import com.mcpgateway.common.util.CryptoUtils;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolHttp;
import com.mcpgateway.entity.ToolMcpNative;
import com.mcpgateway.entity.ToolParamMapping;
import com.mcpgateway.management.dto.ParamMappingDto;
import com.mcpgateway.management.dto.ToolCreateRequestDto;
import com.mcpgateway.management.dto.ToolDto;
import com.mcpgateway.repository.ToolCollectionRepository;
import com.mcpgateway.repository.ToolHttpRepository;
import com.mcpgateway.repository.ToolMcpNativeRepository;
import com.mcpgateway.repository.ToolOutputMappingRepository;
import com.mcpgateway.repository.ToolParamMappingRepository;
import com.mcpgateway.mcp.tool.McpToolRegistrationService;
import com.mcpgateway.repository.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Service
public class ToolManagementService {

    private static final Logger log = LoggerFactory.getLogger(ToolManagementService.class);

    private final ToolRepository toolRepository;
    private final ToolHttpRepository toolHttpRepository;
    private final ToolMcpNativeRepository toolMcpNativeRepository;
    private final ToolParamMappingRepository toolParamMappingRepository;
    private final ToolOutputMappingRepository toolOutputMappingRepository;
    private final ToolCollectionRepository toolCollectionRepository;
    private final CryptoUtils cryptoUtils;
    private final McpToolRegistrationService toolRegistrationService;

    public ToolManagementService(ToolRepository toolRepository,
                                ToolHttpRepository toolHttpRepository,
                                ToolMcpNativeRepository toolMcpNativeRepository,
                                ToolParamMappingRepository toolParamMappingRepository,
                                ToolOutputMappingRepository toolOutputMappingRepository,
                                ToolCollectionRepository toolCollectionRepository,
                                CryptoUtils cryptoUtils,
                                McpToolRegistrationService toolRegistrationService) {
        this.toolRepository = toolRepository;
        this.toolHttpRepository = toolHttpRepository;
        this.toolMcpNativeRepository = toolMcpNativeRepository;
        this.toolParamMappingRepository = toolParamMappingRepository;
        this.toolOutputMappingRepository = toolOutputMappingRepository;
        this.toolCollectionRepository = toolCollectionRepository;
        this.cryptoUtils = cryptoUtils;
        this.toolRegistrationService = toolRegistrationService;
    }

    public Flux<ToolDto> listAll() {
        return toolRepository.findAll().flatMapSequential(this::enrichTool);
    }

    public Mono<ToolDto> create(ToolCreateRequestDto request) {
        if (!"HTTP".equals(request.protocol()) && !"MCP_NATIVE".equals(request.protocol())) {
            return Mono.error(new ValidationException(
                    "Invalid protocol: " + request.protocol() + ". Must be HTTP or MCP_NATIVE"));
        }

        return toolCollectionRepository.findById(request.collectionId())
                .switchIfEmpty(Mono.error(new ResourceNotFoundException(
                        "Collection not found: " + request.collectionId())))
                .flatMap(collection -> toolRepository.findByName(request.name()))
                .hasElement()
                .flatMap(nameExists -> {
                    if (nameExists) {
                        return Mono.error(new ConflictException(
                                "Tool name already exists: " + request.name()));
                    }
                    Tool tool = new Tool();
                    tool.setCollectionId(request.collectionId());
                    tool.setName(request.name());
                    tool.setDisplayName(request.displayName());
                    tool.setDescription(request.description());
                    tool.setProtocol(request.protocol());
                    tool.setStatus("ACTIVE");
                    tool.setTimeoutMs(request.timeoutMs() != null ? request.timeoutMs() : 10000);
                    tool.setRetryCount(request.retryCount() != null ? request.retryCount() : 2);
                    tool.setCircuitBreakerEnabled(
                            request.circuitBreakerEnabled() != null ? request.circuitBreakerEnabled() : false);
                    tool.setCreatedAt(LocalDateTime.now());
                    return toolRepository.save(tool);
                })
                .flatMap(savedTool -> {
                    Mono<?> extensionMono = createExtension(savedTool.getId(), request);
                    Mono<?> paramMappingsMono = createParamMappings(savedTool.getId(), request.paramMappings());
                    return Mono.when(extensionMono, paramMappingsMono)
                            .then(toolRegistrationService.registerTool(savedTool))
                            .then(enrichTool(savedTool));
                });
    }

    public Mono<ToolDto> update(Long id, ToolCreateRequestDto request) {
        return toolRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Tool not found: " + id)))
                .flatMap(existingTool -> {
                    String oldToolName = existingTool.getName();
                    existingTool.setCollectionId(request.collectionId());
                    existingTool.setName(request.name());
                    existingTool.setDisplayName(request.displayName());
                    existingTool.setDescription(request.description());
                    existingTool.setProtocol(request.protocol());
                    existingTool.setTimeoutMs(request.timeoutMs() != null ? request.timeoutMs() : 10000);
                    existingTool.setRetryCount(request.retryCount() != null ? request.retryCount() : 2);
                    existingTool.setCircuitBreakerEnabled(
                            request.circuitBreakerEnabled() != null ? request.circuitBreakerEnabled() : false);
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
                                return Mono.when(extensionMono, paramMappingsMono)
                                        .then(toolRegistrationService.reregisterTool(savedTool, oldToolName))
                                        .then(enrichTool(savedTool));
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
                            toolOutputMappingRepository.deleteByToolId(id)
                    ).then(toolRepository.deleteById(id))
                     .then(toolRegistrationService.unregisterTool(toolName));
                });
    }

    private Mono<ToolDto> enrichTool(Tool tool) {
        Mono<List<ParamMappingDto>> paramMappingsMono = toolParamMappingRepository.findByToolId(tool.getId())
                .map(this::toParamMappingDto)
                .collectList()
                .defaultIfEmpty(Collections.emptyList());

        if ("HTTP".equals(tool.getProtocol())) {
            return paramMappingsMono.flatMap(params ->
                    toolHttpRepository.findByToolId(tool.getId())
                            .map(http -> toToolDto(tool, http, null, params))
                            .defaultIfEmpty(toToolDto(tool, null, null, params)));
        } else if ("MCP_NATIVE".equals(tool.getProtocol())) {
            return paramMappingsMono.flatMap(params ->
                    toolMcpNativeRepository.findByToolId(tool.getId())
                            .map(mcp -> toToolDto(tool, null, mcp, params))
                            .defaultIfEmpty(toToolDto(tool, null, null, params)));
        } else {
            return paramMappingsMono.map(params -> toToolDto(tool, null, null, params));
        }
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
            mcpNative.setEndpoint(request.endpoint());
            mcpNative.setTransport(request.transport());
            mcpNative.setUpstreamToolName(request.upstreamToolName());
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
                    mapping.setBackendParamName(pm.backendParamName());
                    mapping.setParamType(pm.paramType());
                    mapping.setParamDescription(pm.paramDescription());
                    mapping.setParamConstraints(pm.paramConstraints());
                    mapping.setParamLocation(pm.paramLocation());
                    mapping.setRequired(pm.required() != null ? pm.required() : false);
                    mapping.setDefaultValue(pm.defaultValue());
                    return mapping;
                })
                .flatMap(toolParamMappingRepository::save)
                .then();
    }

    private ToolDto toToolDto(Tool tool, ToolHttp http, ToolMcpNative mcpNative,
                              List<ParamMappingDto> paramMappings) {
        return new ToolDto(
                tool.getId(),
                tool.getCollectionId(),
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
