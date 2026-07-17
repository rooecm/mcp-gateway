package com.mcpgateway.management.dto;

public record AuthorizationCreateRequestDto(
    Long clientId,
    Long collectionId,
    String grantedBy
) {}
