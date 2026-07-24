package com.mcpgateway.management.service;

import com.mcpgateway.common.exception.ConflictException;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.entity.ToolCollection;
import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.repository.ToolCollectionRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
public class CollectionManagementService {

    private final ToolCollectionRepository toolCollectionRepository;

    public CollectionManagementService(ToolCollectionRepository toolCollectionRepository) {
        this.toolCollectionRepository = toolCollectionRepository;
    }

    public Flux<CollectionDto> listAll() {
        return toolCollectionRepository.findAll().map(this::toDto);
    }

    public Mono<CollectionDto> create(CollectionCreateRequestDto request) {
        return toolCollectionRepository.findByNamespace(request.namespace())
                .hasElement()
                .flatMap(exists -> {
                    if (exists) {
                        return Mono.error(new ConflictException(
                                "Collection with namespace already exists: " + request.namespace()));
                    }
                    ToolCollection collection = new ToolCollection();
                    collection.setName(request.name());
                    collection.setDescription(request.description());
                    collection.setNamespace(request.namespace());
                    collection.setStatus("ACTIVE");
                    collection.setCreatedAt(LocalDateTime.now());
                    return toolCollectionRepository.save(collection).map(this::toDto);
                });
    }

    public Mono<CollectionDto> update(Long id, CollectionCreateRequestDto request) {
        return toolCollectionRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Collection not found: " + id)))
                .flatMap(collection -> {
                    collection.setName(request.name());
                    collection.setDescription(request.description());
                    collection.setUpdatedAt(LocalDateTime.now());
                    return toolCollectionRepository.save(collection).map(this::toDto);
                });
    }

    public Mono<Void> delete(Long id) {
        return toolCollectionRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Collection not found: " + id)))
                .flatMap(collection -> toolCollectionRepository.deleteById(id));
    }

    private CollectionDto toDto(ToolCollection collection) {
        return new CollectionDto(
                collection.getId(),
                collection.getName(),
                collection.getDescription(),
                collection.getNamespace(),
                collection.getStatus(),
                collection.getCreatedAt(),
                collection.getUpdatedAt()
        );
    }
}
