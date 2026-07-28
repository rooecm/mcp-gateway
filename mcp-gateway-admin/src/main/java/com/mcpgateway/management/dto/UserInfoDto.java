package com.mcpgateway.management.dto;

import java.util.List;

/**
 * User info payload expected by the Soybean Admin frontend.
 */
public record UserInfoDto(
    String userId,
    String userName,
    List<String> roles,
    List<String> buttons
) {}
