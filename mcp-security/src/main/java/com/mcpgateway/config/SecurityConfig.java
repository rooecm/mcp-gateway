package com.mcpgateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.logout.RedirectServerLogoutSuccessHandler;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;

import java.net.URI;

/**
 * Spring Security configuration for the MCP Gateway with layered security.
 * <p>
 * Three {@link SecurityWebFilterChain} beans provide different security strategies:
 * <ul>
 *   <li>{@code /console/**}, {@code /login} &amp; {@code /logout} — form login + logout + CSRF enabled</li>
 *   <li>{@code /manage/**} — HTTP Basic auth + CSRF disabled</li>
 *   <li>All other paths (including {@code /mcp/**}) — no auth + CSRF disabled</li>
 * </ul>
 * API-key authentication for {@code /mcp/**} is handled exclusively by
 * {@code ApiKeyAuthWebFilter} and is not affected by this configuration.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    /**
     * /console/**, /login and /logout — form login + logout + CSRF enabled.
     * <p>
     * Serves the web management console with standard form-based authentication.
     */
    @Bean
    @Order(1)
    SecurityWebFilterChain consoleSecurityFilterChain(ServerHttpSecurity http) {
        RedirectServerLogoutSuccessHandler logoutSuccessHandler = new RedirectServerLogoutSuccessHandler();
        logoutSuccessHandler.setLogoutSuccessUrl(URI.create("/login?logout"));
        return http
            .securityMatcher(ServerWebExchangeMatchers.pathMatchers("/console/**", "/login", "/logout"))
            .csrf(csrf -> csrf.csrfTokenRepository(CookieServerCsrfTokenRepository.withHttpOnlyFalse()))
            .authorizeExchange(exchanges -> exchanges
                .pathMatchers("/login", "/css/**", "/js/**", "/webjars/**").permitAll()
                .anyExchange().authenticated()
            )
            .formLogin(form -> form.loginPage("/login"))
            .logout(logout -> logout.logoutUrl("/logout").logoutSuccessHandler(logoutSuccessHandler))
            .build();
    }

    /**
     * /manage/** — Basic Auth + CSRF disabled.
     * <p>
     * Provides REST API management endpoints with HTTP Basic authentication,
     * convenient for API testing tools (curl, Postman, etc.).
     */
    @Bean
    @Order(2)
    SecurityWebFilterChain manageSecurityFilterChain(ServerHttpSecurity http) {
        return http
            .securityMatcher(ServerWebExchangeMatchers.pathMatchers("/manage/**"))
            .csrf(csrf -> csrf.disable())
            .authorizeExchange(exchanges -> exchanges
                .anyExchange().authenticated()
            )
            .httpBasic(Customizer.withDefaults())
            .build();
    }

    /**
     * All other paths (including /mcp/** and /actuator/**) — no auth + CSRF disabled.
     * <p>
     * API-key authentication for {@code /mcp/**} is handled by
     * {@code ApiKeyAuthWebFilter} outside of Spring Security's filter chain.
     */
    @Bean
    @Order(3)
    SecurityWebFilterChain defaultSecurityFilterChain(ServerHttpSecurity http) {
        return http
            .csrf(csrf -> csrf.disable())
            .authorizeExchange(exchanges -> exchanges
                .pathMatchers("/mcp/**", "/actuator/**").permitAll()
                .anyExchange().permitAll()
            )
            .build();
    }

    /**
     * Admin user details service for /console/** and /manage/** authentication.
     * <p>
     * Creates a single admin user with credentials configured via
     * {@code mcp.gateway.admin.username} and {@code mcp.gateway.admin.password}
     * application properties (defaults: admin / admin123).
     */
    @Bean
    ReactiveUserDetailsService userDetailsService(
            @Value("${mcp.gateway.admin.username:admin}") String username,
            @Value("${mcp.gateway.admin.password:admin123}") String password) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        UserDetails admin = User.withUsername(username)
            .password("{bcrypt}" + encoder.encode(password))
            .roles("ADMIN")
            .build();
        return new MapReactiveUserDetailsService(admin);
    }

    /**
     * Password encoder supporting multiple encoding formats via prefix
     * (e.g. {@code {bcrypt}...}).
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
