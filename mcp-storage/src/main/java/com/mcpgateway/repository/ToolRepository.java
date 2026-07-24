package com.mcpgateway.repository;

import com.mcpgateway.entity.Tool;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ToolRepository extends ReactiveCrudRepository<Tool, Long> {

    Flux<Tool> findByStatus(String status);

    Flux<Tool> findByCollectionId(Long collectionId);

    Mono<Tool> findByName(String name);
}
