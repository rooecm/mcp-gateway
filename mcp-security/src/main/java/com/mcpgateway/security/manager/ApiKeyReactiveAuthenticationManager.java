package com.mcpgateway.security.manager;

import com.github.benmanes.caffeine.cache.Cache;
import com.mcpgateway.common.exception.ApiKeyInvalidException;
import com.mcpgateway.common.util.HashUtils;
import com.mcpgateway.entity.ApiKey;
import com.mcpgateway.entity.ClientToolCollection;
import com.mcpgateway.repository.ApiKeyRepository;
import com.mcpgateway.repository.ClientToolCollectionRepository;
import com.mcpgateway.security.context.ApiKeySecurityContext;
import com.mcpgateway.security.context.AuthCacheEntry;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reactive authentication manager for API-key-based authentication.
 * <p>
 * On each {@link #authenticate(String)} call the raw key is hashed (HMAC-SHA256),
 * the resulting hash is checked against the Caffeine cache, and on cache miss
 * the database is queried via R2DBC. The populated {@link ApiKeySecurityContext}
 * (including authorized collection IDs) is cached and returned.
 * <p>
 * This component is called from two places:
 * <ol>
 *     <li>{@code ApiKeyAuthWebFilter} — on every inbound request to {@code /mcp}</li>
 *     <li>Tool handlers — for authorization checks, leveraging the cache for speed</li>
 * </ol>
 */
@Component
public class ApiKeyReactiveAuthenticationManager {

    private final ApiKeyRepository apiKeyRepository;
    private final ClientToolCollectionRepository clientToolCollectionRepository;
    private final Cache<String, AuthCacheEntry> authCache;
    private final HashUtils hashUtils;

    public ApiKeyReactiveAuthenticationManager(
            ApiKeyRepository apiKeyRepository,
            ClientToolCollectionRepository clientToolCollectionRepository,
            Cache<String, AuthCacheEntry> authCache,
            HashUtils hashUtils) {
        this.apiKeyRepository = apiKeyRepository;
        this.clientToolCollectionRepository = clientToolCollectionRepository;
        this.authCache = authCache;
        this.hashUtils = hashUtils;
    }

    /**
     * Authenticates a raw API key and returns the associated security context.
     *
     * @param rawApiKey the plaintext API key from the {@code X-API-Key} header
     * @return the populated security context (cached for subsequent calls)
     * @throws ApiKeyInvalidException if the key is not found, inactive, or expired
     */
    public Mono<ApiKeySecurityContext> authenticate(String rawApiKey) {
        String keyHash = hashUtils.hashApiKey(rawApiKey);

        // 1. Check cache
        AuthCacheEntry cached = authCache.getIfPresent(keyHash);
        if (cached != null) {
            return Mono.just(cached.getSecurityContext());
        }

        // 2. Cache miss — query R2DBC
        return apiKeyRepository.findByKeyHash(keyHash)
                .switchIfEmpty(Mono.error(new ApiKeyInvalidException("Invalid API key")))
                .flatMap(apiKey -> {
                    // 2a. Check status
                    if (!"ACTIVE".equals(apiKey.getStatus())) {
                        return Mono.error(new ApiKeyInvalidException("API key is " + apiKey.getStatus()));
                    }
                    // 2b. Check expiry
                    if (apiKey.getExpiresAt() != null
                            && apiKey.getExpiresAt().isBefore(LocalDateTime.now())) {
                        return Mono.error(new ApiKeyInvalidException("API key has expired"));
                    }
                    // 2c. Load authorized collections
                    return clientToolCollectionRepository.findByClientId(apiKey.getClientId())
                            .collectList()
                            .map(collections -> {
                                Set<Long> collectionIds = collections.stream()
                                        .map(ClientToolCollection::getCollectionId)
                                        .collect(Collectors.toSet());
                                ApiKeySecurityContext context = new ApiKeySecurityContext(
                                        apiKey.getId(),
                                        apiKey.getClientId(),
                                        collectionIds,
                                        apiKey.getStatus()
                                );
                                // 3. Populate cache
                                authCache.put(keyHash, new AuthCacheEntry(context));
                                return context;
                            });
                });
    }
}
