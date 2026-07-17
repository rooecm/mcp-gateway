package com.mcpgateway.repository;

import com.mcpgateway.entity.SecurityPolicyEntity;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;

public interface SecurityPolicyRepository extends ReactiveCrudRepository<SecurityPolicyEntity, Long> {

    @Query("SELECT * FROM security_policies WHERE (api_key_id = :apiKeyId OR api_key_id IS NULL) AND enabled = TRUE ORDER BY priority ASC")
    Flux<SecurityPolicyEntity> findApplicablePolicies(@Param("apiKeyId") Long apiKeyId);

    Flux<SecurityPolicyEntity> findByApiKeyId(Long apiKeyId);
}
