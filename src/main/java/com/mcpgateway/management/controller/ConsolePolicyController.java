package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.PolicyCreateRequestDto;
import com.mcpgateway.management.service.PolicyManagementService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Console controller for security policy management.
 * <p>
 * Provides list, create and delete operations via Thymeleaf views
 * and form POST redirects. Policies can be global (apiKeyId = null)
 * or scoped to a specific API key.
 */
@Controller
@RequestMapping("/console/policies")
public class ConsolePolicyController {

    private final PolicyManagementService policyManagementService;

    public ConsolePolicyController(PolicyManagementService policyManagementService) {
        this.policyManagementService = policyManagementService;
    }

    /**
     * List all security policies.
     *
     * @param model the Thymeleaf model
     * @return view name {@code "policies"}
     */
    @GetMapping("")
    public Mono<String> listPolicies(Model model) {
        return policyManagementService.listAll()
                .collectList()
                .doOnNext(policies -> model.addAttribute("policies", policies))
                .then(Mono.just("policies"));
    }

    /**
     * Create a new security policy.
     *
     * @param apiKeyId optional API key ID (null for global policies)
     * @param name     the policy display name
     * @param type     the policy type (RATE_LIMIT / IP_WHITELIST / TOOL_ACCESS / TIME_WINDOW)
     * @param config   the policy configuration as a JSON string
     * @param priority the evaluation priority (lower = higher priority)
     * @param enabled  whether the policy is active
     * @return redirect to the policies list
     */
    @PostMapping("")
    public Mono<String> createPolicy(ServerWebExchange exchange) {
        return exchange.getFormData().flatMap(formData -> {
            String apiKeyIdStr = formData.getFirst("apiKeyId");
            Long apiKeyId = (apiKeyIdStr != null && !apiKeyIdStr.isEmpty())
                    ? Long.parseLong(apiKeyIdStr) : null;
            String name = formData.getFirst("name");
            String type = formData.getFirst("type");
            String config = formData.getFirst("config");
            String priorityStr = formData.getFirst("priority");
            Integer priority = (priorityStr != null && !priorityStr.isEmpty())
                    ? Integer.parseInt(priorityStr) : null;
            Boolean enabled = "on".equals(formData.getFirst("enabled"))
                    || "true".equals(formData.getFirst("enabled"));
            PolicyCreateRequestDto request = new PolicyCreateRequestDto(apiKeyId, name, type, config, priority, enabled);
            return policyManagementService.create(request)
                    .then(Mono.just("redirect:/console/policies"));
        });
    }

    /**
     * Permanently delete a policy.
     *
     * @param id the policy ID
     * @return redirect to the policies list
     */
    @PostMapping("/{id}/delete")
    public Mono<String> deletePolicy(@PathVariable Long id) {
        return policyManagementService.delete(id)
                .then(Mono.just("redirect:/console/policies"));
    }
}
