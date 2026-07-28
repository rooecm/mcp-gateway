package com.mcpgateway.config;

import com.mcpgateway.security.jwt.BearerTokenServerAuthenticationConverter;
import com.mcpgateway.security.jwt.JwtReactiveAuthenticationManager;
import com.mcpgateway.security.jwt.JwtTokenService;
import com.mcpgateway.security.jwt.TokenExpiredServerAuthenticationEntryPoint;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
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
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.authentication.ServerAuthenticationEntryPointFailureHandler;
import org.springframework.security.web.server.authentication.logout.RedirectServerLogoutSuccessHandler;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;

import java.net.URI;

/**
 * Spring Security configuration for the MCP Gateway with layered security.
 * <p>
 * Four {@link SecurityWebFilterChain} beans provide different security strategies:
 * <ul>
 *   <li>{@code /auth/**} — permitAll + CSRF disabled (REST login / token refresh)</li>
 *   <li>{@code /console/**}, {@code /login} &amp; {@code /logout} — form login + logout + CSRF enabled</li>
 *   <li>{@code /manage/**} — Bearer JWT auth (primary) + HTTP Basic (fallback) + CSRF disabled</li>
 *   <li>All other paths (including {@code /mcp/**}) — no auth + CSRF disabled</li>
 * </ul>
 * API-key authentication for {@code /mcp/**} is handled exclusively by
 * {@code ApiKeyAuthWebFilter} and is not affected by this configuration.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    /**
     * /auth/** — permitAll + CSRF disabled.
     * <p>
     * REST authentication endpoints (login, getUserInfo, refreshToken) served
     * by mcp-gateway-admin; credential/token checks happen inside the
     * controller, so no Spring Security authentication is required here.
     */
    @Bean
    @Order(0)
    SecurityWebFilterChain authSecurityFilterChain(ServerHttpSecurity http) {
        return http
            .securityMatcher(ServerWebExchangeMatchers.pathMatchers("/auth/**"))
            .csrf(csrf -> csrf.disable())
            .authorizeExchange(exchanges -> exchanges
                .anyExchange().permitAll()
            )
            .build();
    }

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
     * /manage/** — Bearer JWT auth (primary) + HTTP Basic (fallback) + CSRF disabled.
     * <p>
     * REST API management endpoints. Requests carrying an
     * {@code Authorization: Bearer <accessToken>} header are authenticated by
     * the JWT {@link AuthenticationWebFilter}; requests without a Bearer
     * header fall through to HTTP Basic (curl, Postman, etc.). Any
     * authentication failure (invalid/expired token or missing credentials)
     * yields HTTP 200 with {@code {"code":"9999","msg":"token expired"}} so
     * the frontend can run its silent token-refresh flow.
     */
    @Bean
    @Order(2)
    SecurityWebFilterChain manageSecurityFilterChain(ServerHttpSecurity http, JwtTokenService jwtTokenService) {
        TokenExpiredServerAuthenticationEntryPoint entryPoint = new TokenExpiredServerAuthenticationEntryPoint();
        AuthenticationWebFilter jwtAuthFilter =
            new AuthenticationWebFilter(new JwtReactiveAuthenticationManager(jwtTokenService));
        jwtAuthFilter.setServerAuthenticationConverter(new BearerTokenServerAuthenticationConverter());
        jwtAuthFilter.setAuthenticationFailureHandler(new ServerAuthenticationEntryPointFailureHandler(entryPoint));
        return http
            .securityMatcher(ServerWebExchangeMatchers.pathMatchers("/manage/**"))
            .csrf(csrf -> csrf.disable())
            .authorizeExchange(exchanges -> exchanges
                .anyExchange().authenticated()
            )
            .httpBasic(Customizer.withDefaults())
            .exceptionHandling(handling -> handling.authenticationEntryPoint(entryPoint))
            .addFilterAt(jwtAuthFilter, SecurityWebFiltersOrder.AUTHENTICATION)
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
