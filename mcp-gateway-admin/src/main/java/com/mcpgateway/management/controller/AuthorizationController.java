package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.management.dto.AuthorizationCreateRequestDto;
import com.mcpgateway.management.dto.AuthorizationDto;
import com.mcpgateway.management.service.AuthorizationService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/manage/authorizations")
public class AuthorizationController {

    private final AuthorizationService authorizationService;

    public AuthorizationController(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    @GetMapping
    public Mono<ApiResponse<PageResult<AuthorizationDto>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long collectionId) {
        return authorizationService.listPage(current, size, clientId, collectionId)
                .map(ApiResponse::ok);
    }

    @PostMapping
    public Mono<ApiResponse<AuthorizationDto>> create(
            @RequestBody AuthorizationCreateRequestDto request) {
        return authorizationService.create(request)
                .map(ApiResponse::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ApiResponse<Void>> delete(@PathVariable Long id) {
        return authorizationService.delete(id)
                .thenReturn(ApiResponse.ok());
    }
}
