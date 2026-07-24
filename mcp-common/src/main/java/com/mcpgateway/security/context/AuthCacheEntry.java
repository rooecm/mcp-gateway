package com.mcpgateway.security.context;

import lombok.Getter;

/**
 * Wrapper value object stored in the Caffeine auth cache, keyed by API key hash.
 */
@Getter
public class AuthCacheEntry {

    private final ApiKeySecurityContext securityContext;

    public AuthCacheEntry(ApiKeySecurityContext securityContext) {
        this.securityContext = securityContext;
    }
}
