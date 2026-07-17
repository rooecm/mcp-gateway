package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolHttp;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Mono;

public interface ToolHttpRepository extends ReactiveCrudRepository<ToolHttp, Long> {

    Mono<ToolHttp> findByToolId(Long toolId);

    @Modifying
    @Query("DELETE FROM mcp_tools_http WHERE tool_id = :toolId")
    Mono<Void> deleteByToolId(@Param("toolId") Long toolId);
}
