package com.mcpgateway.repository;

import com.mcpgateway.entity.SecurityPolicyEntity;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SecurityPolicyRepository extends ReactiveCrudRepository<SecurityPolicyEntity, Long> {

    @Query("SELECT * FROM security_policies WHERE (api_key_id = :apiKeyId OR api_key_id IS NULL) AND enabled = TRUE ORDER BY priority ASC")
    Flux<SecurityPolicyEntity> findApplicablePolicies(@Param("apiKeyId") Long apiKeyId);

    Flux<SecurityPolicyEntity> findByApiKeyId(Long apiKeyId);

    /**
     * 分页查询安全策略列表，搜索条件均为可选（null 时不过滤）。
     */
    @Query("SELECT * FROM security_policies"
            + " WHERE (:name IS NULL OR name LIKE CONCAT('%', :name, '%'))"
            + " AND (:type IS NULL OR type = :type)"
            + " AND (:enabled IS NULL OR enabled = :enabled)"
            + " ORDER BY id DESC LIMIT :size OFFSET :offset")
    Flux<SecurityPolicyEntity> findPage(@Param("name") String name,
                                        @Param("type") String type,
                                        @Param("enabled") Boolean enabled,
                                        @Param("size") long size,
                                        @Param("offset") long offset);

    /**
     * 统计满足搜索条件的策略总数，条件语义与 {@link #findPage} 一致。
     */
    @Query("SELECT COUNT(*) FROM security_policies"
            + " WHERE (:name IS NULL OR name LIKE CONCAT('%', :name, '%'))"
            + " AND (:type IS NULL OR type = :type)"
            + " AND (:enabled IS NULL OR enabled = :enabled)")
    Mono<Long> countByFilters(@Param("name") String name,
                              @Param("type") String type,
                              @Param("enabled") Boolean enabled);
}
