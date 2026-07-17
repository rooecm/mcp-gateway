package com.mcpgateway.management.dto;

public record PolicyCreateRequestDto(
    Long apiKeyId,  // nullable, null = 全局策略
    String name,
    String type,
    String config,
    Integer priority,
    Boolean enabled
) {}
