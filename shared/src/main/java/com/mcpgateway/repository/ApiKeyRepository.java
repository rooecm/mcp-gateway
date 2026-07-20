package com.mcpgateway.repository;

import com.mcpgateway.entity.ApiKey;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ApiKeyRepository extends ReactiveCrudRepository<ApiKey, Long> {

    Mono<ApiKey> findByKeyHash(String keyHash);

    Flux<ApiKey> findByClientId(Long clientId);
}
