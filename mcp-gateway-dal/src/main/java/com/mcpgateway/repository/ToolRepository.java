package com.mcpgateway.repository;

import com.mcpgateway.entity.Tool;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ToolRepository extends ReactiveCrudRepository<Tool, Long> {

    Flux<Tool> findByStatus(String status);

    Mono<Tool> findByName(String name);

    /**
     * 分页查询工具列表，搜索条件均为可选（null 时不过滤）。
     */
    @Query("SELECT * FROM mcp_tools"
            + " WHERE (:name IS NULL OR name LIKE CONCAT('%', :name, '%'))"
            + " AND (:protocol IS NULL OR protocol = :protocol)"
            + " AND (:status IS NULL OR status = :status)"
            + " ORDER BY id DESC LIMIT :size OFFSET :offset")
    Flux<Tool> findPage(@Param("name") String name,
                        @Param("protocol") String protocol,
                        @Param("status") String status,
                        @Param("size") long size,
                        @Param("offset") long offset);

    /**
     * 统计满足搜索条件的工具总数，条件语义与 {@link #findPage} 一致。
     */
    @Query("SELECT COUNT(*) FROM mcp_tools"
            + " WHERE (:name IS NULL OR name LIKE CONCAT('%', :name, '%'))"
            + " AND (:protocol IS NULL OR protocol = :protocol)"
            + " AND (:status IS NULL OR status = :status)")
    Mono<Long> countByFilters(@Param("name") String name,
                              @Param("protocol") String protocol,
                              @Param("status") String status);
}
