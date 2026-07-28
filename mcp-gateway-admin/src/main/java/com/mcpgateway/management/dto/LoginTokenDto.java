package com.mcpgateway.management.dto;

/**
 * Token pair returned by login and refresh endpoints.
 */
public record LoginTokenDto(
    String token,
    String refreshToken
) {}
