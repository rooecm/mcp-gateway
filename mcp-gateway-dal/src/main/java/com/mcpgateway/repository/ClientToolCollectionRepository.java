package com.mcpgateway.repository;

import com.mcpgateway.entity.ClientToolCollection;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ClientToolCollectionRepository extends ReactiveCrudRepository<ClientToolCollection, Long> {

    Flux<ClientToolCollection> findByClientId(Long clientId);

    Flux<ClientToolCollection> findByCollectionId(Long collectionId);

    @Modifying
    @Query("DELETE FROM mcp_client_tool_collections WHERE client_id = :clientId AND collection_id = :collectionId")
    Mono<Void> deleteByClientIdAndCollectionId(@Param("clientId") Long clientId, @Param("collectionId") Long collectionId);
}
