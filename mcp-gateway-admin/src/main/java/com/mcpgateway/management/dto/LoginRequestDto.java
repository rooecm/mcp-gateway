package com.mcpgateway.management.dto;

/**
 * Login request payload from the Soybean Admin frontend.
 */
public record LoginRequestDto(
    String userName,
    String password
) {}
