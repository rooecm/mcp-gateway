package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.management.dto.OpenApiImportRequestDto;
import com.mcpgateway.management.dto.ToolDto;
import com.mcpgateway.management.service.OpenApiImportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/manage/openapi")
public class OpenApiImportController {

    private static final Logger log = LoggerFactory.getLogger(OpenApiImportController.class);

    private final OpenApiImportService openApiImportService;

    public OpenApiImportController(OpenApiImportService openApiImportService) {
        this.openApiImportService = openApiImportService;
    }

    @PostMapping("/import")
    public Mono<ApiResponse<List<ToolDto>>> importOpenApi(@RequestBody OpenApiImportRequestDto request) {
        return openApiImportService.importOpenApi(request)
                .map(ApiResponse::ok)
                .onErrorResume(e -> {
                    log.error("OpenAPI import failed: {}", e.getMessage(), e);
                    return Mono.just(ApiResponse.error(ApiResponse.CODE_VALIDATION, e.getMessage()));
                });
    }
}
