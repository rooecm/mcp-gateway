package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.management.dto.CollectionToolDto;
import com.mcpgateway.management.dto.IdNameDto;
import com.mcpgateway.management.service.CollectionManagementService;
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
@RequestMapping("/manage/collections")
public class CollectionController {

    private final CollectionManagementService collectionManagementService;

    public CollectionController(CollectionManagementService collectionManagementService) {
        this.collectionManagementService = collectionManagementService;
    }

    @GetMapping
    public Mono<ApiResponse<PageResult<CollectionDto>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String namespace,
            @RequestParam(required = false) String status) {
        return collectionManagementService.listPage(current, size, name, namespace, status)
                .map(ApiResponse::ok);
    }

    /**
     * 全量集合 {id, name} 列表（不分页），供前端下拉选择使用。
     */
    @GetMapping("/all")
    public Mono<ApiResponse<List<IdNameDto>>> listAllOptions() {
        return collectionManagementService.listAll()
                .map(collection -> new IdNameDto(collection.id(), collection.name()))
                .collectList()
                .map(ApiResponse::ok);
    }

    /**
     * 查询指定集合下关联的工具列表（不分页），供前端弹框展示使用。
     */
    @GetMapping("/{id}/tools")
    public Mono<ApiResponse<List<CollectionToolDto>>> listToolsByCollection(@PathVariable Long id) {
        return collectionManagementService.listToolsByCollectionId(id)
                .collectList()
                .map(ApiResponse::ok);
    }

    @PostMapping
    public Mono<ApiResponse<CollectionDto>> create(@RequestBody CollectionCreateRequestDto request) {
        return collectionManagementService.create(request)
                .map(ApiResponse::ok);
    }

    @PutMapping("/{id}")
    public Mono<ApiResponse<CollectionDto>> update(@PathVariable Long id,
                                                   @RequestBody CollectionCreateRequestDto request) {
        return collectionManagementService.update(id, request)
                .map(ApiResponse::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ApiResponse<Void>> delete(@PathVariable Long id) {
        return collectionManagementService.delete(id)
                .thenReturn(ApiResponse.ok());
    }
}
