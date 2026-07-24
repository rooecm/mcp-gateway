package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.ApiKeyCreateRequestDto;
import com.mcpgateway.management.dto.ApiKeyDto;
import com.mcpgateway.management.service.ApiKeyManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
    public Mono<ResponseEntity<List<ApiKeyDto>>> listAll() {
        return apiKeyManagementService.listAll()
                .collectList()
                .map(ResponseEntity::ok);
    }

    @PostMapping
    public Mono<ResponseEntity<ApiKeyDto>> create(@RequestBody ApiKeyCreateRequestDto request) {
        return apiKeyManagementService.create(request)
                .map(dto -> ResponseEntity.status(HttpStatus.CREATED).body(dto));
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<ApiKeyDto>> update(@PathVariable Long id,
                                                  @RequestBody ApiKeyCreateRequestDto request) {
        return apiKeyManagementService.update(id, request)
                .map(ResponseEntity::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable Long id) {
        return apiKeyManagementService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }

    @PostMapping("/{id}/revoke")
    public Mono<ResponseEntity<Void>> revoke(@PathVariable Long id) {
        return apiKeyManagementService.revoke(id)
                .thenReturn(ResponseEntity.ok().build());
    }
}
