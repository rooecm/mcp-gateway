package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.management.dto.ToolCreateRequestDto;
import com.mcpgateway.management.dto.ToolDto;
import com.mcpgateway.management.service.ToolManagementService;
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

@RestController
@RequestMapping("/manage/tools")
public class ToolController {

    private final ToolManagementService toolManagementService;

    public ToolController(ToolManagementService toolManagementService) {
        this.toolManagementService = toolManagementService;
    }

    @GetMapping
    public Mono<ApiResponse<PageResult<ToolDto>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String protocol,
            @RequestParam(required = false) String status) {
        return toolManagementService.listPage(current, size, name, protocol, status)
                .map(ApiResponse::ok);
    }

    @PostMapping
    public Mono<ApiResponse<ToolDto>> create(@RequestBody ToolCreateRequestDto request) {
        return toolManagementService.create(request)
                .map(ApiResponse::ok);
    }

    @PutMapping("/{id}")
    public Mono<ApiResponse<ToolDto>> update(@PathVariable Long id,
                                             @RequestBody ToolCreateRequestDto request) {
        return toolManagementService.update(id, request)
                .map(ApiResponse::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ApiResponse<Void>> delete(@PathVariable Long id) {
        return toolManagementService.delete(id)
                .thenReturn(ApiResponse.ok());
    }
}
