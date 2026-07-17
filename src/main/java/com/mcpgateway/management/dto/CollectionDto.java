package com.mcpgateway.management.dto;

import java.time.LocalDateTime;

public record CollectionDto(
    Long id,
    String name,
    String description,
    String namespace,
    String status,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
