package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.AuthorizationCreateRequestDto;
import com.mcpgateway.management.service.AuthorizationService;
import com.mcpgateway.repository.ClientRepository;
import com.mcpgateway.repository.ToolCollectionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Console controller for client-collection authorization management.
 * <p>
 * Provides list, create and delete operations via Thymeleaf views
 * and form POST redirects.
 */
@Controller
@RequestMapping("/console/authorization")
public class ConsoleAuthorizationController {

    private final AuthorizationService authorizationService;
    private final ClientRepository clientRepository;
    private final ToolCollectionRepository toolCollectionRepository;

    public ConsoleAuthorizationController(AuthorizationService authorizationService,
                                          ClientRepository clientRepository,
                                          ToolCollectionRepository toolCollectionRepository) {
        this.authorizationService = authorizationService;
        this.clientRepository = clientRepository;
        this.toolCollectionRepository = toolCollectionRepository;
    }

    /**
     * List all authorization mappings with client and collection dropdowns
     * for the create form.
     *
     * @param model the Thymeleaf model
     * @return view name {@code "authorization"}
     */
    @GetMapping("")
    public Mono<String> listAuthorizations(Model model) {
        return authorizationService.listAll()
                .collectList()
                .doOnNext(auths -> model.addAttribute("authorizations", auths))
                .then(clientRepository.findAll().collectList())
                .doOnNext(clients -> model.addAttribute("clients", clients))
                .then(toolCollectionRepository.findAll().collectList())
                .doOnNext(collections -> model.addAttribute("collections", collections))
                .then(Mono.just("authorization"));
    }

    /**
     * Grant a client access to a tool collection.
     *
     * @param clientId     the client ID
     * @param collectionId the collection ID
     * @param grantedBy    the user granting the authorization
     * @return redirect to the authorization list
     */
    @PostMapping("")
    public Mono<String> createAuthorization(ServerWebExchange exchange) {
        return exchange.getFormData().flatMap(formData -> {
            Long clientId = Long.parseLong(formData.getFirst("clientId"));
            Long collectionId = Long.parseLong(formData.getFirst("collectionId"));
            String grantedBy = formData.getFirst("grantedBy");
            AuthorizationCreateRequestDto request = new AuthorizationCreateRequestDto(clientId, collectionId, grantedBy);
            return authorizationService.create(request)
                    .then(Mono.just("redirect:/console/authorization"));
        });
    }

    /**
     * Revoke a client-collection authorization.
     *
     * @param id the authorization ID
     * @return redirect to the authorization list
     */
    @PostMapping("/{id}/delete")
    public Mono<String> deleteAuthorization(@PathVariable Long id) {
        return authorizationService.delete(id)
                .then(Mono.just("redirect:/console/authorization"));
    }
}
