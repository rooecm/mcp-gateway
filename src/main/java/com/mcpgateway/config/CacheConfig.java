package com.mcpgateway.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mcpgateway.security.context.AuthCacheEntry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Provides the Caffeine auth cache bean.
 * Cache key is the HMAC-SHA256 hash of the API key; value is the security context.
 */
@Configuration
public class CacheConfig {

    @Bean
    public Cache<String, AuthCacheEntry> authCache(
            @Value("${mcp.gateway.auth-cache.ttl-minutes:5}") int ttlMinutes,
            @Value("${mcp.gateway.auth-cache.max-size:10000}") int maxSize) {
        return Caffeine.newBuilder()
                .expireAfterWrite(ttlMinutes, TimeUnit.MINUTES)
                .maximumSize(maxSize)
                .recordStats()
                .build();
    }
}
