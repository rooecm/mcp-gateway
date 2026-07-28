package com.mcpgateway.management.dto;

public record CollectionCreateRequestDto(
    String name,
    String description,
    String namespace,
    String status
) {}
