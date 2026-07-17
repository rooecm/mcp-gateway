package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.ApiKeyCreateRequestDto;
import com.mcpgateway.management.service.ApiKeyManagementService;
import com.mcpgateway.repository.ClientRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * Console controller for API Key management.
 * <p>
 * Provides list, create, revoke and delete operations via Thymeleaf views
 * and form POST redirects.
 */
@Controller
@RequestMapping("/console/api-keys")
public class ConsoleApiKeyController {

    private final ApiKeyManagementService apikeyManagementService;
    private final ClientRepository clientRepository;

    public ConsoleApiKeyController(ApiKeyManagementService apikeyManagementService,
                                   ClientRepository clientRepository) {
        this.apikeyManagementService = apikeyManagementService;
        this.clientRepository = clientRepository;
    }

    /**
     * List all API keys with the client dropdown for the create form.
     *
     * @param model the Thymeleaf model
     * @return view name {@code "apikeys"}
     */
    @GetMapping("")
    public Mono<String> listApiKeys(Model model) {
        return apikeyManagementService.listAll()
                .collectList()
                .doOnNext(keys -> model.addAttribute("apiKeys", keys))
                .then(clientRepository.findAll().collectList())
                .doOnNext(clients -> model.addAttribute("clients", clients))
                .then(Mono.just("apikeys"));
    }

    /**
     * Create a new API key.
     *
     * @param clientId  the associated client ID
     * @param name      the display name for the key
     * @param expiresAt optional expiry date-time (ISO local date-time string)
     * @return redirect to the API keys list
     */
    @PostMapping("")
    public Mono<String> createApiKey(ServerWebExchange exchange) {
        return exchange.getFormData().flatMap(formData -> {
            Long clientId = Long.parseLong(formData.getFirst("clientId"));
            String name = formData.getFirst("name");
            String expiresAt = formData.getFirst("expiresAt");
            LocalDateTime expiresAtTime = (expiresAt != null && !expiresAt.isEmpty())
                    ? LocalDateTime.parse(expiresAt) : null;
            ApiKeyCreateRequestDto request = new ApiKeyCreateRequestDto(clientId, name, expiresAtTime);
            return apikeyManagementService.create(request)
                    .then(Mono.just("redirect:/console/api-keys"));
        });
    }

    /**
     * Revoke (soft-delete) an API key.
     *
     * @param id the API key ID
     * @return redirect to the API keys list
     */
    @PostMapping("/{id}/revoke")
    public Mono<String> revokeApiKey(@PathVariable Long id) {
        return apikeyManagementService.revoke(id)
                .then(Mono.just("redirect:/console/api-keys"));
    }

    /**
     * Permanently delete an API key.
     *
     * @param id the API key ID
     * @return redirect to the API keys list
     */
    @PostMapping("/{id}/delete")
    public Mono<String> deleteApiKey(@PathVariable Long id) {
        return apikeyManagementService.delete(id)
                .then(Mono.just("redirect:/console/api-keys"));
    }
}
