package com.mcpgateway.management.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.common.util.HashUtils;
import com.mcpgateway.common.util.KeyGenerator;
import com.mcpgateway.entity.ApiKey;
import com.mcpgateway.management.dto.ApiKeyCreateRequestDto;
import com.mcpgateway.management.dto.ApiKeyDto;
import com.mcpgateway.repository.ApiKeyRepository;
import com.mcpgateway.repository.ClientRepository;
import com.mcpgateway.security.context.AuthCacheEntry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ApiKeyManagementService {

    private final ApiKeyRepository apiKeyRepository;
    private final ClientRepository clientRepository;
    private final KeyGenerator keyGenerator;
    private final HashUtils hashUtils;
    private final Cache<String, AuthCacheEntry> authCache;

    public ApiKeyManagementService(ApiKeyRepository apiKeyRepository,
                                   ClientRepository clientRepository,
                                   KeyGenerator keyGenerator,
                                   HashUtils hashUtils,
                                   @Qualifier("authCache") Cache<String, AuthCacheEntry> authCache) {
        this.apiKeyRepository = apiKeyRepository;
        this.clientRepository = clientRepository;
        this.keyGenerator = keyGenerator;
        this.hashUtils = hashUtils;
        this.authCache = authCache;
    }

    public Flux<ApiKeyDto> listAll() {
        return apiKeyRepository.findAll().map(this::toDto);
    }

    /**
     * 分页查询 API Key 列表，status 为可选搜索条件。
     *
     * @param current 页码（从 1 开始）
     * @param size    页大小
     * @param status  状态精确匹配，可选
     * @return 分页结果
     */
    public Mono<PageResult<ApiKeyDto>> listPage(long current, long size, String status) {
        long safeCurrent = PageQuerySupport.sanitizeCurrent(current);
        long safeSize = PageQuerySupport.sanitizeSize(size);
        String statusFilter = PageQuerySupport.normalize(status);

        Mono<List<ApiKeyDto>> recordsMono = apiKeyRepository
                .findPage(statusFilter, safeSize, PageQuerySupport.offset(safeCurrent, safeSize))
                .map(this::toDto)
                .collectList();
        Mono<Long> totalMono = apiKeyRepository.countByFilters(statusFilter);
        return Mono.zip(recordsMono, totalMono)
                .map(tuple -> new PageResult<>(tuple.getT1(), safeCurrent, safeSize, tuple.getT2()));
    }

    public Mono<ApiKeyDto> create(ApiKeyCreateRequestDto request) {
        return clientRepository.findById(request.clientId())
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Client not found: " + request.clientId())))
                .flatMap(client -> {
                    KeyGenerator.GeneratedKey generatedKey = keyGenerator.generate();
                    ApiKey apiKey = new ApiKey();
                    apiKey.setClientId(request.clientId());
                    apiKey.setKeyPrefix(generatedKey.keyPrefix());
                    apiKey.setKeyHash(generatedKey.keyHash());
                    apiKey.setKeySalt(generatedKey.keySalt());
                    apiKey.setName(request.name());
                    apiKey.setExpiresAt(request.expiresAt());
                    apiKey.setStatus("ACTIVE");
                    apiKey.setCreatedAt(LocalDateTime.now());
                    return apiKeyRepository.save(apiKey)
                            .map(saved -> new ApiKeyDto(
                                    saved.getId(),
                                    saved.getClientId(),
                                    saved.getKeyPrefix(),
                                    saved.getName(),
                                    saved.getStatus(),
                                    saved.getExpiresAt(),
                                    saved.getCreatedAt(),
                                    generatedKey.rawKey()
                            ));
                });
    }

    public Mono<ApiKeyDto> update(Long id, ApiKeyCreateRequestDto request) {
        return apiKeyRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("API Key not found: " + id)))
                .flatMap(apiKey -> {
                    apiKey.setName(request.name());
                    apiKey.setExpiresAt(request.expiresAt());
                    apiKey.setUpdatedAt(LocalDateTime.now());
                    return apiKeyRepository.save(apiKey)
                            .doOnSuccess(saved -> authCache.invalidate(apiKey.getKeyHash()))
                            .map(this::toDto);
                });
    }

    public Mono<Void> delete(Long id) {
        return apiKeyRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("API Key not found: " + id)))
                .flatMap(apiKey -> apiKeyRepository.deleteById(id)
                        .doOnSuccess(v -> authCache.invalidate(apiKey.getKeyHash())));
    }

    public Mono<Void> revoke(Long id) {
        return apiKeyRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("API Key not found: " + id)))
                .flatMap(apiKey -> {
                    apiKey.setStatus("REVOKED");
                    apiKey.setUpdatedAt(LocalDateTime.now());
                    return apiKeyRepository.save(apiKey)
                            .doOnSuccess(saved -> authCache.invalidate(apiKey.getKeyHash()))
                            .then();
                });
    }

    private ApiKeyDto toDto(ApiKey apiKey) {
        return new ApiKeyDto(
                apiKey.getId(),
                apiKey.getClientId(),
                apiKey.getKeyPrefix(),
                apiKey.getName(),
                apiKey.getStatus(),
                apiKey.getExpiresAt(),
                apiKey.getCreatedAt(),
                null
        );
    }
}
