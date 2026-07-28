package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolCollectionMapping;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;

/**
 * 工具-集合多对多映射仓库接口。
 *
 * <p>提供按 {@code toolId} / {@code collectionId} 查询映射记录、仅查询关联 ID
 * 列表，以及按 {@code toolId} / {@code collectionId} 批量删除映射记录的能力。
 */
public interface ToolCollectionMappingRepository extends ReactiveCrudRepository<ToolCollectionMapping, Long> {

    /**
     * 查询指定工具的全部集合映射记录。
     */
    Flux<ToolCollectionMapping> findByToolId(Long toolId);

    /**
     * 查询指定集合下的全部工具映射记录。
     */
    Flux<ToolCollectionMapping> findByCollectionId(Long collectionId);

    /**
     * 批量查询多个工具的集合映射记录，用于分页场景下一次性加载
     * 当页工具的全部集合关联，避免 N+1 查询。
     */
    Flux<ToolCollectionMapping> findByToolIdIn(Collection<Long> toolIds);

    /**
     * 仅返回工具所属的集合 ID 列表，避免加载完整实体。
     */
    @Query("SELECT collection_id FROM mcp_tool_collection_mappings WHERE tool_id = :toolId")
    Flux<Long> findCollectionIdsByToolId(@Param("toolId") Long toolId);

    /**
     * 按 toolId 批量删除映射记录（工具被删除或重新归类时调用）。
     */
    @Modifying
    @Query("DELETE FROM mcp_tool_collection_mappings WHERE tool_id = :toolId")
    Mono<Void> deleteByToolId(@Param("toolId") Long toolId);

    /**
     * 按 collectionId 批量删除映射记录（集合被删除时调用）。
     */
    @Modifying
    @Query("DELETE FROM mcp_tool_collection_mappings WHERE collection_id = :collectionId")
    Mono<Void> deleteByCollectionId(@Param("collectionId") Long collectionId);
}
