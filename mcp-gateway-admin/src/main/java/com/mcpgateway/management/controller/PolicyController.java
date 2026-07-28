package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.management.dto.PolicyCreateRequestDto;
import com.mcpgateway.management.dto.PolicyDto;
import com.mcpgateway.management.service.PolicyManagementService;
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
@RequestMapping("/manage/policies")
public class PolicyController {

    private final PolicyManagementService policyManagementService;

    public PolicyController(PolicyManagementService policyManagementService) {
        this.policyManagementService = policyManagementService;
    }

    @GetMapping
    public Mono<ApiResponse<PageResult<PolicyDto>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Boolean enabled) {
        return policyManagementService.listPage(current, size, name, type, enabled)
                .map(ApiResponse::ok);
    }

    @PostMapping
    public Mono<ApiResponse<PolicyDto>> create(@RequestBody PolicyCreateRequestDto request) {
        return policyManagementService.create(request)
                .map(ApiResponse::ok);
    }

    @PutMapping("/{id}")
    public Mono<ApiResponse<PolicyDto>> update(@PathVariable Long id,
                                               @RequestBody PolicyCreateRequestDto request) {
        return policyManagementService.update(id, request)
                .map(ApiResponse::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ApiResponse<Void>> delete(@PathVariable Long id) {
        return policyManagementService.delete(id)
                .thenReturn(ApiResponse.ok());
    }
}
