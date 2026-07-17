package com.mcpgateway.management.controller;

import com.mcpgateway.repository.ApiKeyRepository;
import com.mcpgateway.repository.ToolCollectionRepository;
import com.mcpgateway.repository.ToolInvocationLogRepository;
import com.mcpgateway.repository.ToolRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import reactor.core.publisher.Mono;

/**
 * Controller for the dashboard and import pages under {@code /console}.
 * <p>
 * The dashboard aggregates counts of tools, API keys and collections
 * and renders them as summary cards. The import page is a placeholder
 * for the OpenAPI import feature.
 */
@Controller
@RequestMapping("/console")
public class DashboardController {

    private final ToolRepository toolRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ToolCollectionRepository toolCollectionRepository;
    private final ToolInvocationLogRepository toolInvocationLogRepository;

    public DashboardController(ToolRepository toolRepository,
                               ApiKeyRepository apiKeyRepository,
                               ToolCollectionRepository toolCollectionRepository,
                               ToolInvocationLogRepository toolInvocationLogRepository) {
        this.toolRepository = toolRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.toolCollectionRepository = toolCollectionRepository;
        this.toolInvocationLogRepository = toolInvocationLogRepository;
    }

    /**
     * Dashboard summary page.
     *
     * @param model the Thymeleaf model
     * @return view name {@code "dashboard"}
     */
    @GetMapping({"", "/"})
    public Mono<String> dashboard(Model model) {
        return toolRepository.count()
                .doOnNext(count -> model.addAttribute("toolCount", count))
                .then(apiKeyRepository.count())
                .doOnNext(count -> model.addAttribute("apiKeyCount", count))
                .then(toolCollectionRepository.count())
                .doOnNext(count -> model.addAttribute("collectionCount", count))
                .then(Mono.just("dashboard"));
    }

    /**
     * OpenAPI import page (placeholder).
     *
     * @return view name {@code "import"}
     */
    @GetMapping("/import")
    public String importPage() {
        return "import";
    }
}
