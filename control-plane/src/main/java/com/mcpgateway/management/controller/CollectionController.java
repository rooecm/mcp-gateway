package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.management.service.CollectionManagementService;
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
@RequestMapping("/manage/collections")
public class CollectionController {

    private final CollectionManagementService collectionManagementService;

    public CollectionController(CollectionManagementService collectionManagementService) {
        this.collectionManagementService = collectionManagementService;
    }

    @GetMapping
    public Mono<ResponseEntity<List<CollectionDto>>> listAll() {
        return collectionManagementService.listAll()
                .collectList()
                .map(ResponseEntity::ok);
    }

    @PostMapping
    public Mono<ResponseEntity<CollectionDto>> create(@RequestBody CollectionCreateRequestDto request) {
        return collectionManagementService.create(request)
                .map(dto -> ResponseEntity.status(HttpStatus.CREATED).body(dto));
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<CollectionDto>> update(@PathVariable Long id,
                                                       @RequestBody CollectionCreateRequestDto request) {
        return collectionManagementService.update(id, request)
                .map(ResponseEntity::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable Long id) {
        return collectionManagementService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }
}
