package com.mcpgateway.management.dto;

import java.time.LocalDateTime;

public record ApiKeyCreateRequestDto(
    Long clientId,
    String name,
    LocalDateTime expiresAt  // nullable
) {}
