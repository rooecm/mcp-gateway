package com.mcpgateway.management.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.entity.ClientToolCollection;
import com.mcpgateway.management.dto.AuthorizationCreateRequestDto;
import com.mcpgateway.management.dto.AuthorizationDto;
import com.mcpgateway.repository.ApiKeyRepository;
import com.mcpgateway.repository.ClientToolCollectionRepository;
import com.mcpgateway.security.context.AuthCacheEntry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
public class AuthorizationService {

    private final ClientToolCollectionRepository ctcRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final Cache<String, AuthCacheEntry> authCache;

    public AuthorizationService(ClientToolCollectionRepository ctcRepository,
                                ApiKeyRepository apiKeyRepository,
                                @Qualifier("authCache") Cache<String, AuthCacheEntry> authCache) {
        this.ctcRepository = ctcRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.authCache = authCache;
    }

    public Flux<AuthorizationDto> listAll() {
        return ctcRepository.findAll().map(this::toDto);
    }

    public Mono<AuthorizationDto> create(AuthorizationCreateRequestDto request) {
        ClientToolCollection ctc = new ClientToolCollection();
        ctc.setClientId(request.clientId());
        ctc.setCollectionId(request.collectionId());
        ctc.setGrantedBy(request.grantedBy());
        ctc.setGrantedAt(LocalDateTime.now());
        return ctcRepository.save(ctc)
                .flatMap(saved -> invalidateCacheForClient(request.clientId())
                        .thenReturn(toDto(saved)));
    }

    public Mono<Void> delete(Long id) {
        return ctcRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Authorization not found: " + id)))
                .flatMap(ctc -> ctcRepository.deleteById(id)
                        .then(invalidateCacheForClient(ctc.getClientId())));
    }

    private Mono<Void> invalidateCacheForClient(Long clientId) {
        return apiKeyRepository.findByClientId(clientId)
                .doOnNext(apiKey -> authCache.invalidate(apiKey.getKeyHash()))
                .then();
    }

    private AuthorizationDto toDto(ClientToolCollection ctc) {
        return new AuthorizationDto(
                ctc.getId(),
                ctc.getClientId(),
                ctc.getCollectionId(),
                ctc.getGrantedAt(),
                ctc.getGrantedBy()
        );
    }
}
