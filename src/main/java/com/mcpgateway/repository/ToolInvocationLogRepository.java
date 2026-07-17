package com.mcpgateway.repository;

import com.mcpgateway.entity.ToolInvocationLog;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

public interface ToolInvocationLogRepository extends ReactiveCrudRepository<ToolInvocationLog, Long> {

    Flux<ToolInvocationLog> findByToolId(Long toolId);

    @Query("SELECT COUNT(*) AS cnt FROM tool_invocation_logs WHERE status = :status AND invoked_at >= :startTime")
    Mono<Long> countByStatusAndInvokedAtAfter(@Param("status") String status, @Param("startTime") LocalDateTime startTime);
}
