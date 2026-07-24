package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolOutputMapping;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ToolOutputMappingRepository extends ReactiveCrudRepository<ToolOutputMapping, Long> {

    Flux<ToolOutputMapping> findByToolId(Long toolId);

    @Modifying
    @Query("DELETE FROM mcp_tool_output_mappings WHERE tool_id = :toolId")
    Mono<Void> deleteByToolId(@Param("toolId") Long toolId);
}
