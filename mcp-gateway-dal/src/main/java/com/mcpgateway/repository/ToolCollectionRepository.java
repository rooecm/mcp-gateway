package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolCollection;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ToolCollectionRepository extends ReactiveCrudRepository<ToolCollection, Long> {

    Mono<ToolCollection> findByNamespace(String namespace);

    /**
     * 分页查询工具集合列表，搜索条件均为可选（null 时不过滤）。
     */
    @Query("SELECT * FROM mcp_tool_collections"
            + " WHERE (:name IS NULL OR name LIKE CONCAT('%', :name, '%'))"
            + " AND (:namespace IS NULL OR namespace LIKE CONCAT('%', :namespace, '%'))"
            + " AND (:status IS NULL OR status = :status)"
            + " ORDER BY id DESC LIMIT :size OFFSET :offset")
    Flux<ToolCollection> findPage(@Param("name") String name,
                                  @Param("namespace") String namespace,
                                  @Param("status") String status,
                                  @Param("size") long size,
                                  @Param("offset") long offset);

    /**
     * 统计满足搜索条件的集合总数，条件语义与 {@link #findPage} 一致。
     */
    @Query("SELECT COUNT(*) FROM mcp_tool_collections"
            + " WHERE (:name IS NULL OR name LIKE CONCAT('%', :name, '%'))"
            + " AND (:namespace IS NULL OR namespace LIKE CONCAT('%', :namespace, '%'))"
            + " AND (:status IS NULL OR status = :status)")
    Mono<Long> countByFilters(@Param("name") String name,
                              @Param("namespace") String namespace,
                              @Param("status") String status);
}
