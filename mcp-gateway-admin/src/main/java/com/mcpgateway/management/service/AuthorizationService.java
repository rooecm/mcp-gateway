package com.mcpgateway.management.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.mcpgateway.common.api.PageResult;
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
import java.util.List;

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

    /**
     * 分页查询授权关系列表，搜索条件均为可选。
     *
     * @param current      页码（从 1 开始）
     * @param size         页大小
     * @param clientId     客户端 ID 精确匹配，可选
     * @param collectionId 集合 ID 精确匹配，可选
     * @return 分页结果
     */
    public Mono<PageResult<AuthorizationDto>> listPage(long current, long size,
                                                       Long clientId, Long collectionId) {
        long safeCurrent = PageQuerySupport.sanitizeCurrent(current);
        long safeSize = PageQuerySupport.sanitizeSize(size);

        Mono<List<AuthorizationDto>> recordsMono = ctcRepository
                .findPage(clientId, collectionId, safeSize, PageQuerySupport.offset(safeCurrent, safeSize))
                .map(this::toDto)
                .collectList();
        Mono<Long> totalMono = ctcRepository.countByFilters(clientId, collectionId);
        return Mono.zip(recordsMono, totalMono)
                .map(tuple -> new PageResult<>(tuple.getT1(), safeCurrent, safeSize, tuple.getT2()));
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
