package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolParamMapping;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ToolParamMappingRepository extends ReactiveCrudRepository<ToolParamMapping, Long> {

    Flux<ToolParamMapping> findByToolId(Long toolId);

    @Modifying
    @Query("DELETE FROM mcp_tool_param_mappings WHERE tool_id = :toolId")
    Mono<Void> deleteByToolId(@Param("toolId") Long toolId);
}
