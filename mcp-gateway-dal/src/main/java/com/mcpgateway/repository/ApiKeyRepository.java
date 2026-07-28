package com.mcpgateway.repository;

import com.mcpgateway.entity.ApiKey;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ApiKeyRepository extends ReactiveCrudRepository<ApiKey, Long> {

    Mono<ApiKey> findByKeyHash(String keyHash);

    Flux<ApiKey> findByClientId(Long clientId);

    /**
     * 分页查询 API Key 列表，status 为可选搜索条件（null 时不过滤）。
     */
    @Query("SELECT * FROM api_keys"
            + " WHERE (:status IS NULL OR status = :status)"
            + " ORDER BY id DESC LIMIT :size OFFSET :offset")
    Flux<ApiKey> findPage(@Param("status") String status,
                          @Param("size") long size,
                          @Param("offset") long offset);

    /**
     * 统计满足搜索条件的 API Key 总数，条件语义与 {@link #findPage} 一致。
     */
    @Query("SELECT COUNT(*) FROM api_keys WHERE (:status IS NULL OR status = :status)")
    Mono<Long> countByFilters(@Param("status") String status);
}
