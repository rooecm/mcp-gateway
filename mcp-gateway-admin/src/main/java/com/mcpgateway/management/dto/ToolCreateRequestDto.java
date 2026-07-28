package com.mcpgateway.management.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.List;

public record ToolCreateRequestDto(
    @JsonAlias({"collectionId"})
    @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
    List<Long> collectionIds,
    String name,
    String displayName,
    String description,
    String protocol,  // "HTTP" 或 "MCP_NATIVE"
    String status,  // "ACTIVE" 或 "INACTIVE"，可选，创建时为空默认 ACTIVE
    Integer timeoutMs,
    Integer retryCount,
    Boolean circuitBreakerEnabled,
    // HTTP 扩展
    String endpoint,
    String httpMethod,
    String backendAuthType,
    String backendAuthConfig,  // 明文，Service 层用 CryptoUtils 加密
    // MCP_NATIVE 扩展
    String transport,
    String upstreamToolName,
    // 参数映射
    List<ParamMappingDto> paramMappings
) {}
