package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.ToolCreateRequestDto;
import com.mcpgateway.management.dto.ToolDto;
import com.mcpgateway.management.service.ToolManagementService;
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
@RequestMapping("/manage/tools")
public class ToolController {

    private final ToolManagementService toolManagementService;

    public ToolController(ToolManagementService toolManagementService) {
        this.toolManagementService = toolManagementService;
    }

    @GetMapping
    public Mono<ResponseEntity<List<ToolDto>>> listAll() {
        return toolManagementService.listAll()
                .collectList()
                .map(ResponseEntity::ok);
    }

    @PostMapping
    public Mono<ResponseEntity<ToolDto>> create(@RequestBody ToolCreateRequestDto request) {
        return toolManagementService.create(request)
                .map(dto -> ResponseEntity.status(HttpStatus.CREATED).body(dto));
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<ToolDto>> update(@PathVariable Long id,
                                                 @RequestBody ToolCreateRequestDto request) {
        return toolManagementService.update(id, request)
                .map(ResponseEntity::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable Long id) {
        return toolManagementService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }
}
