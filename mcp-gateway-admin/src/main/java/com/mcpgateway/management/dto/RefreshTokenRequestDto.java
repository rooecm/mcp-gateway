package com.mcpgateway.management.dto;

/**
 * Refresh token request payload.
 */
public record RefreshTokenRequestDto(
    String refreshToken
) {}
