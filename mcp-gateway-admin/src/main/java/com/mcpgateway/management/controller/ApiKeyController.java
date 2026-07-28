package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.management.dto.ApiKeyCreateRequestDto;
import com.mcpgateway.management.dto.ApiKeyDto;
import com.mcpgateway.management.dto.ApiKeyOptionDto;
import com.mcpgateway.management.service.ApiKeyManagementService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/manage/api-keys")
public class ApiKeyController {

    private final ApiKeyManagementService apiKeyManagementService;

    public ApiKeyController(ApiKeyManagementService apiKeyManagementService) {
        this.apiKeyManagementService = apiKeyManagementService;
    }

    @GetMapping
    public Mono<ApiResponse<PageResult<ApiKeyDto>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String status) {
        return apiKeyManagementService.listPage(current, size, status)
                .map(ApiResponse::ok);
    }

    /**
     * 全量 API Key {id, name, keyPrefix} 列表（不分页），供前端下拉
     * 选择使用；不包含敏感的 hash/salt 字段。
     */
    @GetMapping("/all")
    public Mono<ApiResponse<List<ApiKeyOptionDto>>> listAllOptions() {
        return apiKeyManagementService.listAll()
                .map(apiKey -> new ApiKeyOptionDto(apiKey.id(), apiKey.name(), apiKey.keyPrefix()))
                .collectList()
                .map(ApiResponse::ok);
    }

    @PostMapping
    public Mono<ApiResponse<ApiKeyDto>> create(@RequestBody ApiKeyCreateRequestDto request) {
        return apiKeyManagementService.create(request)
                .map(ApiResponse::ok);
    }

    @PutMapping("/{id}")
    public Mono<ApiResponse<ApiKeyDto>> update(@PathVariable Long id,
                                               @RequestBody ApiKeyCreateRequestDto request) {
        return apiKeyManagementService.update(id, request)
                .map(ApiResponse::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ApiResponse<Void>> delete(@PathVariable Long id) {
        return apiKeyManagementService.delete(id)
                .thenReturn(ApiResponse.ok());
    }

    @PostMapping("/{id}/revoke")
    public Mono<ApiResponse<Void>> revoke(@PathVariable Long id) {
        return apiKeyManagementService.revoke(id)
                .thenReturn(ApiResponse.ok());
    }
}
