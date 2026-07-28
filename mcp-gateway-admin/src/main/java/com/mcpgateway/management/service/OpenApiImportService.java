package com.mcpgateway.management.service;

import com.mcpgateway.management.dto.CollectionCreateRequestDto;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.management.dto.OpenApiImportRequestDto;
import com.mcpgateway.management.dto.ToolCreateRequestDto;
import com.mcpgateway.management.dto.ToolDto;
import com.mcpgateway.management.converter.OpenApiToToolConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * Orchestrates the import of an OpenAPI specification into the MCP Gateway.
 * <p>
 * The service:
 * <ol>
 *   <li>Resolves the spec content from {@code specContent} or fetches it
 *       from {@code specUrl} via {@link WebClient}.</li>
 *   <li>Resolves the target collection — uses the provided {@code collectionId}
 *       or creates a new collection from the namespace.</li>
 *   <li>Parses the spec with {@link OpenApiToToolConverter} (blocking — offloaded
 *       to {@code boundedElastic}).</li>
 *   <li>Creates each tool via {@link ToolManagementService#create}. Individual
 *       failures (e.g. name conflicts) are logged and skipped.</li>
 * </ol>
 */
@Service
public class OpenApiImportService {

    private static final Logger log = LoggerFactory.getLogger(OpenApiImportService.class);

    private final OpenApiToToolConverter openApiConverter;
    private final ToolManagementService toolManagementService;
    private final CollectionManagementService collectionManagementService;
    private final WebClient.Builder webClientBuilder;

    public OpenApiImportService(OpenApiToToolConverter openApiConverter,
                                ToolManagementService toolManagementService,
                                CollectionManagementService collectionManagementService,
                                WebClient.Builder webClientBuilder) {
        this.openApiConverter = openApiConverter;
        this.toolManagementService = toolManagementService;
        this.collectionManagementService = collectionManagementService;
        this.webClientBuilder = webClientBuilder;
    }

    /**
     * Imports an OpenAPI specification and creates the corresponding tools.
     *
     * @param request the import request containing spec content/URL, collection
     *                ID, and namespace
     * @return a {@link Mono} emitting the list of successfully created
     *         {@link ToolDto} objects
     */
    public Mono<List<ToolDto>> importOpenApi(OpenApiImportRequestDto request) {
        return resolveSpecContent(request)
                .flatMap(specContent -> {
                    String namespace = (request.namespace() != null && !request.namespace().isBlank())
                            ? request.namespace()
                            : "imported";

                    Mono<Long> collectionIdMono;
                    if (request.collectionId() != null) {
                        collectionIdMono = Mono.just(request.collectionId());
                    } else {
                        collectionIdMono = collectionManagementService.create(
                                new CollectionCreateRequestDto(namespace,
                                        "Imported from OpenAPI",
                                        namespace,
                                        null)
                        ).map(CollectionDto::id);
                    }

                    return collectionIdMono.flatMap(cid ->
                            // swagger-parser is a blocking library — offload to boundedElastic
                            Mono.fromCallable(() -> openApiConverter.convert(specContent, cid, namespace))
                                    .subscribeOn(Schedulers.boundedElastic())
                                    .flatMap(toolRequests -> createTools(toolRequests, namespace))
                    );
                });
    }

    /**
     * Resolves the spec content: uses {@code specContent} directly if present,
     * otherwise fetches from {@code specUrl}.
     */
    private Mono<String> resolveSpecContent(OpenApiImportRequestDto request) {
        if (request.specContent() != null && !request.specContent().isBlank()) {
            return Mono.just(request.specContent());
        }
        if (request.specUrl() != null && !request.specUrl().isBlank()) {
            return webClientBuilder.build()
                    .get()
                    .uri(request.specUrl())
                    .retrieve()
                    .bodyToMono(String.class);
        }
        return Mono.error(new IllegalArgumentException(
                "Either specContent or specUrl must be provided"));
    }

    /**
     * Creates tools one by one. Individual failures are logged and skipped.
     */
    private Mono<List<ToolDto>> createTools(List<ToolCreateRequestDto> toolRequests, String namespace) {
        return Flux.fromIterable(toolRequests)
                .concatMap(toolRequest ->
                        toolManagementService.create(toolRequest)
                                .doOnSuccess(tool -> log.info(
                                        "Imported tool '{}' from namespace '{}'",
                                        tool.name(), namespace))
                                .onErrorResume(e -> {
                                    log.warn("Failed to create tool '{}' during OpenAPI import: {}",
                                            toolRequest.name(), e.getMessage());
                                    return Mono.empty();
                                })
                )
                .collectList();
    }
}
