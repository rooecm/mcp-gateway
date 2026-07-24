package com.mcpgateway.management.dto;

import java.time.LocalDateTime;

public record PolicyDto(
    Long id,
    Long apiKeyId,
    String name,
    String type,  // RATE_LIMIT / IP_WHITELIST / TOOL_ACCESS / TIME_WINDOW
    String config,  // JSON string
    Integer priority,
    Boolean enabled,
    LocalDateTime createdAt
) {}
