package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.management.dto.ClientCreateRequestDto;
import com.mcpgateway.management.dto.ClientSummaryDto;
import com.mcpgateway.management.service.ClientManagementService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/manage/clients")
public class ClientController {

    private final ClientManagementService clientManagementService;

    public ClientController(ClientManagementService clientManagementService) {
        this.clientManagementService = clientManagementService;
    }

    @GetMapping
    public Mono<ApiResponse<List<ClientSummaryDto>>> listAll() {
        return clientManagementService.listAll()
                .collectList()
                .map(ApiResponse::ok);
    }

    @PostMapping
    public Mono<ApiResponse<ClientSummaryDto>> create(@RequestBody ClientCreateRequestDto request) {
        return clientManagementService.create(request)
                .map(ApiResponse::ok);
    }
}
