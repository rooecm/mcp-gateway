package com.mcpgateway.security.context;

import lombok.Getter;

import java.util.Set;

/**
 * Immutable security context populated after successful API key authentication.
 * Propagated through the Reactor Context to downstream handlers and filters.
 *
 * @param apiKeyId                the database ID of the authenticated API key
 * @param clientId                the database ID of the owning client
 * @param authorizedCollectionIds the set of tool-collection IDs this client is authorized to access
 * @param status                  the API key status (should be "ACTIVE")
 */
@Getter
public class ApiKeySecurityContext {

    private final Long apiKeyId;
    private final Long clientId;
    private final Set<Long> authorizedCollectionIds;
    private final String status;

    public ApiKeySecurityContext(Long apiKeyId, Long clientId, Set<Long> authorizedCollectionIds, String status) {
        this.apiKeyId = apiKeyId;
        this.clientId = clientId;
        this.authorizedCollectionIds = authorizedCollectionIds;
        this.status = status;
    }
}
