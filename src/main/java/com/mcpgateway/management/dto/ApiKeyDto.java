package com.mcpgateway.management.dto;

import java.time.LocalDateTime;

public record ApiKeyDto(
    Long id,
    Long clientId,
    String keyPrefix,
    String name,
    String status,
    LocalDateTime expiresAt,
    LocalDateTime createdAt,
    String rawKey  // 仅创建时返回，其他时候为 null
) {}
