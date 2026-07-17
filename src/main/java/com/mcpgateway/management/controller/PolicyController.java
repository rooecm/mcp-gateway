package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.PolicyCreateRequestDto;
import com.mcpgateway.management.dto.PolicyDto;
import com.mcpgateway.management.service.PolicyManagementService;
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
@RequestMapping("/manage/policies")
public class PolicyController {

    private final PolicyManagementService policyManagementService;

    public PolicyController(PolicyManagementService policyManagementService) {
        this.policyManagementService = policyManagementService;
    }

    @GetMapping
    public Mono<ResponseEntity<List<PolicyDto>>> listAll() {
        return policyManagementService.listAll()
                .collectList()
                .map(ResponseEntity::ok);
    }

    @PostMapping
    public Mono<ResponseEntity<PolicyDto>> create(@RequestBody PolicyCreateRequestDto request) {
        return policyManagementService.create(request)
                .map(dto -> ResponseEntity.status(HttpStatus.CREATED).body(dto));
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<PolicyDto>> update(@PathVariable Long id,
                                                   @RequestBody PolicyCreateRequestDto request) {
        return policyManagementService.update(id, request)
                .map(ResponseEntity::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable Long id) {
        return policyManagementService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }
}
