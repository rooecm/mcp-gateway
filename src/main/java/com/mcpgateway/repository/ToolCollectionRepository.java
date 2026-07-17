package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolCollection;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface ToolCollectionRepository extends ReactiveCrudRepository<ToolCollection, Long> {

    Mono<ToolCollection> findByNamespace(String namespace);
}
