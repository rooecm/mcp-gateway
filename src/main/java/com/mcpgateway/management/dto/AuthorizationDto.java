package com.mcpgateway.management.dto;

import java.time.LocalDateTime;

public record AuthorizationDto(
    Long id,
    Long clientId,
    Long collectionId,
    LocalDateTime grantedAt,
    String grantedBy
) {}
