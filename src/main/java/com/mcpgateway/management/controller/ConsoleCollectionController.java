package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.service.CollectionManagementService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Console controller for tool collection management.
 * <p>
 * Provides list, create and delete operations via Thymeleaf views
 * and form POST redirects.
 */
@Controller
@RequestMapping("/console/collections")
public class ConsoleCollectionController {

    private final CollectionManagementService collectionManagementService;

    public ConsoleCollectionController(CollectionManagementService collectionManagementService) {
        this.collectionManagementService = collectionManagementService;
    }

    /**
     * List all tool collections.
     *
     * @param model the Thymeleaf model
     * @return view name {@code "collections"}
     */
    @GetMapping("")
    public Mono<String> listCollections(Model model) {
        return collectionManagementService.listAll()
                .collectList()
                .doOnNext(collections -> model.addAttribute("collections", collections))
                .then(Mono.just("collections"));
    }

    /**
     * Create a new tool collection.
     *
     * @param name        the collection display name
     * @param description the collection description
     * @param namespace   the unique namespace identifier
     * @return redirect to the collections list
     */
    @PostMapping("")
    public Mono<String> createCollection(ServerWebExchange exchange) {
        return exchange.getFormData().flatMap(formData -> {
            String name = formData.getFirst("name");
            String description = formData.getFirst("description");
            String namespace = formData.getFirst("namespace");
            CollectionCreateRequestDto request = new CollectionCreateRequestDto(name, description, namespace);
            return collectionManagementService.create(request)
                    .then(Mono.just("redirect:/console/collections"));
        });
    }

    /**
     * Permanently delete a collection.
     *
     * @param id the collection ID
     * @return redirect to the collections list
     */
    @PostMapping("/{id}/delete")
    public Mono<String> deleteCollection(@PathVariable Long id) {
        return collectionManagementService.delete(id)
                .then(Mono.just("redirect:/console/collections"));
    }
}
