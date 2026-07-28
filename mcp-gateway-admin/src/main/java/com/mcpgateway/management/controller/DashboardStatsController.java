package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.management.dto.DashboardStatsDto;
import com.mcpgateway.repository.ApiKeyRepository;
import com.mcpgateway.repository.ClientRepository;
import com.mcpgateway.repository.ToolCollectionRepository;
import com.mcpgateway.repository.ToolRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * 仪表盘统计 REST 接口（与 Console 页面的 DashboardController 相互独立）。
 */
@RestController
@RequestMapping("/manage/dashboard")
public class DashboardStatsController {

    private final ToolRepository toolRepository;
    private final ToolCollectionRepository toolCollectionRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ClientRepository clientRepository;

    public DashboardStatsController(ToolRepository toolRepository,
                                    ToolCollectionRepository toolCollectionRepository,
                                    ApiKeyRepository apiKeyRepository,
                                    ClientRepository clientRepository) {
        this.toolRepository = toolRepository;
        this.toolCollectionRepository = toolCollectionRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.clientRepository = clientRepository;
    }

    @GetMapping("/stats")
    public Mono<ApiResponse<DashboardStatsDto>> stats() {
        return Mono.zip(
                        toolRepository.count(),
                        toolCollectionRepository.count(),
                        apiKeyRepository.count(),
                        clientRepository.count())
                .map(tuple -> new DashboardStatsDto(
                        tuple.getT1(), tuple.getT2(), tuple.getT3(), tuple.getT4()))
                .map(ApiResponse::ok);
    }
}
