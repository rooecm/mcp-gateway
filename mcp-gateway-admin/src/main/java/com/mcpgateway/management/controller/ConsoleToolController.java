package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.ToolCreateRequestDto;
import com.mcpgateway.management.service.ToolManagementService;
import com.mcpgateway.repository.ToolCollectionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Console controller for tool management.
 * <p>
 * Provides list, create and delete operations via Thymeleaf views
 * and form POST redirects. The create form supports both HTTP and
 * MCP_NATIVE protocol-specific extension fields.
 */
@Controller
@RequestMapping("/console/tools")
public class ConsoleToolController {

    private final ToolManagementService toolManagementService;
    private final ToolCollectionRepository toolCollectionRepository;

    public ConsoleToolController(ToolManagementService toolManagementService,
                                 ToolCollectionRepository toolCollectionRepository) {
        this.toolManagementService = toolManagementService;
        this.toolCollectionRepository = toolCollectionRepository;
    }

    /**
     * List all tools with the collection dropdown for the create form.
     *
     * @param model the Thymeleaf model
     * @return view name {@code "tools"}
     */
    @GetMapping("")
    public Mono<String> listTools(Model model) {
        return toolManagementService.listAll()
                .collectList()
                .doOnNext(tools -> model.addAttribute("tools", tools))
                .then(toolCollectionRepository.findAll().collectList())
                .doOnNext(collections -> {
                    model.addAttribute("collections", collections);
                    Map<Long, String> collectionNames = collections.stream()
                            .collect(Collectors.toMap(c -> c.getId(), c -> c.getName()));
                    model.addAttribute("collectionNames", collectionNames);
                })
                .then(Mono.just("tools"));
    }

    /**
     * Create a new tool.
     * <p>
     * Supports both HTTP and MCP_NATIVE protocol-specific fields. Optional
     * parameters (timeout, retry, circuit breaker) fall back to service-layer
     * defaults when not provided.
     *
     * @param collectionIds         the parent collection IDs (multi-select)
     * @param name                  the unique tool name
     * @param displayName           the display name
     * @param description           the tool description
     * @param protocol              {@code HTTP} or {@code MCP_NATIVE}
     * @param timeoutMs             optional timeout in milliseconds
     * @param retryCount            optional retry count
     * @param circuitBreakerEnabled optional circuit breaker flag
     * @param endpoint              HTTP or MCP endpoint URL
     * @param httpMethod            HTTP method (for HTTP protocol)
     * @param backendAuthType       backend authentication type
     * @param backendAuthConfig     backend authentication config (plaintext)
     * @param transport             MCP transport type (for MCP_NATIVE protocol)
     * @param upstreamToolName      upstream tool name (for MCP_NATIVE protocol)
     * @return redirect to the tools list
     */
    @PostMapping("")
    public Mono<String> createTool(ServerWebExchange exchange) {
        return exchange.getFormData().flatMap(formData -> {
            List<Long> collectionIds = formData.getOrDefault("collectionIds", List.of()).stream()
                    .filter(cid -> cid != null && !cid.isEmpty())
                    .map(Long::parseLong)
                    .collect(Collectors.toList());
            String name = formData.getFirst("name");
            String displayName = formData.getFirst("displayName");
            String description = formData.getFirst("description");
            String protocol = formData.getFirst("protocol");
            String timeoutMsStr = formData.getFirst("timeoutMs");
            Integer timeoutMs = (timeoutMsStr != null && !timeoutMsStr.isEmpty())
                    ? Integer.parseInt(timeoutMsStr) : null;
            String retryCountStr = formData.getFirst("retryCount");
            Integer retryCount = (retryCountStr != null && !retryCountStr.isEmpty())
                    ? Integer.parseInt(retryCountStr) : null;
            Boolean circuitBreakerEnabled = "on".equals(formData.getFirst("circuitBreakerEnabled"))
                    || "true".equals(formData.getFirst("circuitBreakerEnabled"));
            String endpoint = formData.getFirst("endpoint");
            String httpMethod = formData.getFirst("httpMethod");
            String backendAuthType = formData.getFirst("backendAuthType");
            String backendAuthConfig = formData.getFirst("backendAuthConfig");
            String transport = formData.getFirst("transport");
            String upstreamToolName = formData.getFirst("upstreamToolName");

            ToolCreateRequestDto request = new ToolCreateRequestDto(
                    collectionIds, name, displayName, description, protocol,
                    null,  // status not handled via form, defaults to ACTIVE in service
                    timeoutMs, retryCount, circuitBreakerEnabled,
                    endpoint, httpMethod, backendAuthType, backendAuthConfig,
                    transport, upstreamToolName,
                    null  // paramMappings not handled via form for now
            );
            return toolManagementService.create(request)
                    .then(Mono.just("redirect:/console/tools"));
        });
    }

    /**
     * Permanently delete a tool (cascades to extension and mapping tables).
     *
     * @param id the tool ID
     * @return redirect to the tools list
     */
    @PostMapping("/{id}/delete")
    public Mono<String> deleteTool(@PathVariable Long id) {
        return toolManagementService.delete(id)
                .then(Mono.just("redirect:/console/tools"));
    }
}
