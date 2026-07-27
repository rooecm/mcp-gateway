package com.mcpgateway.management.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ToolDto(
    Long id,
    List<Long> collectionIds,
    String name,
    String displayName,
    String description,
    String protocol,
    String status,
    Integer timeoutMs,
    Integer retryCount,
    Boolean circuitBreakerEnabled,
    // HTTP 扩展字段（protocol=HTTP 时填充）
    String endpoint,
    String httpMethod,
    String backendAuthType,
    // MCP_NATIVE 扩展字段（protocol=MCP_NATIVE 时填充）
    String transport,
    String upstreamToolName,
    // 参数映射列表
    List<ParamMappingDto> paramMappings,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
