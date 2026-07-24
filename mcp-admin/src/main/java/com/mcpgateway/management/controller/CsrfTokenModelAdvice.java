package com.mcpgateway.management.controller;

import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Makes the CSRF token available to all Thymeleaf templates by adding
 * the resolved {@link CsrfToken} to the model under the key {@code _csrf}.
 * <p>
 * In Spring WebFlux (unlike Spring MVC) the CSRF token is not automatically
 * exposed to the view layer. This advice resolves the {@code Mono<CsrfToken>}
 * stored by {@code CsrfWebFilter} in the exchange attributes and publishes it
 * as a model attribute so Thymeleaf templates can reference
 * {@code ${_csrf.token}} and {@code ${_csrf.headerName}}.
 */
@ControllerAdvice
public class CsrfTokenModelAdvice {

    @ModelAttribute("_csrf")
    public Mono<CsrfToken> csrfToken(ServerWebExchange exchange) {
        return exchange.getAttributeOrDefault(CsrfToken.class.getName(), Mono.empty());
    }
}
