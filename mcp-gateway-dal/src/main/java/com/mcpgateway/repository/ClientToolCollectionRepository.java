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

    /**
     * 分页查询授权关系列表，搜索条件均为可选（null 时不过滤）。
     */
    @Query("SELECT * FROM mcp_client_tool_collections"
            + " WHERE (:clientId IS NULL OR client_id = :clientId)"
            + " AND (:collectionId IS NULL OR collection_id = :collectionId)"
            + " ORDER BY id DESC LIMIT :size OFFSET :offset")
    Flux<ClientToolCollection> findPage(@Param("clientId") Long clientId,
                                        @Param("collectionId") Long collectionId,
                                        @Param("size") long size,
                                        @Param("offset") long offset);

    /**
     * 统计满足搜索条件的授权关系总数，条件语义与 {@link #findPage} 一致。
     */
    @Query("SELECT COUNT(*) FROM mcp_client_tool_collections"
            + " WHERE (:clientId IS NULL OR client_id = :clientId)"
            + " AND (:collectionId IS NULL OR collection_id = :collectionId)")
    Mono<Long> countByFilters(@Param("clientId") Long clientId,
                              @Param("collectionId") Long collectionId);
}
