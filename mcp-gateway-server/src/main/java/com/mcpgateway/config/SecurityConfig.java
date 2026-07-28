package com.mcpgateway.config;

import com.mcpgateway.security.jwt.BearerTokenServerAuthenticationConverter;
import com.mcpgateway.security.jwt.JwtReactiveAuthenticationManager;
import com.mcpgateway.security.jwt.JwtTokenService;
import com.mcpgateway.security.jwt.TokenExpiredServerAuthenticationEntryPoint;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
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
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.authentication.HttpBasicServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authentication.ServerAuthenticationEntryPointFailureHandler;

/**
 * Spring Security configuration for the MCP Gateway with layered security.
 * <p>
 * Three {@link SecurityWebFilterChain} beans provide different security strategies:
 * <ul>
 *   <li>{@code /auth/**} — permitAll + CSRF disabled (REST login / token refresh)</li>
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
     * /manage/** — Bearer JWT auth (primary) + HTTP Basic (fallback) + CSRF disabled.
     * <p>
     * REST API management endpoints. Requests carrying an
     * {@code Authorization: Bearer <accessToken>} header are authenticated by
     * the JWT {@link AuthenticationWebFilter}; requests without a Bearer
     * header fall through to HTTP Basic (curl, Postman, etc.).
     * <p>
     * Authentication failure semantics differ by credential type:
     * <ul>
     *   <li>Bearer request (invalid/expired token) — HTTP 200 with
     *       {@code {"code":"9999","msg":"token expired"}} so the frontend can
     *       run its silent token-refresh flow.</li>
     *   <li>No credentials or bad Basic credentials — standard HTTP 401 with
     *       a {@code WWW-Authenticate: Basic} header for curl/script users.</li>
     * </ul>
     */
    @Bean
    @Order(1)
    SecurityWebFilterChain manageSecurityFilterChain(ServerHttpSecurity http, JwtTokenService jwtTokenService) {
        TokenExpiredServerAuthenticationEntryPoint tokenExpiredEntryPoint =
            new TokenExpiredServerAuthenticationEntryPoint();
        ServerAuthenticationEntryPoint basicEntryPoint = new HttpBasicServerAuthenticationEntryPoint();
        // Bearer requests keep the 200+9999 frontend contract; all other
        // unauthenticated requests get a standard 401 Basic challenge.
        ServerAuthenticationEntryPoint delegatingEntryPoint = (exchange, ex) -> {
            String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            if (authorization != null && authorization.startsWith("Bearer ")) {
                return tokenExpiredEntryPoint.commence(exchange, ex);
            }
            return basicEntryPoint.commence(exchange, ex);
        };
        AuthenticationWebFilter jwtAuthFilter =
            new AuthenticationWebFilter(new JwtReactiveAuthenticationManager(jwtTokenService));
        jwtAuthFilter.setServerAuthenticationConverter(new BearerTokenServerAuthenticationConverter());
        jwtAuthFilter.setAuthenticationFailureHandler(
            new ServerAuthenticationEntryPointFailureHandler(tokenExpiredEntryPoint));
        return http
            .securityMatcher(ServerWebExchangeMatchers.pathMatchers("/manage/**"))
            .csrf(csrf -> csrf.disable())
            .authorizeExchange(exchanges -> exchanges
                .anyExchange().authenticated()
            )
            .httpBasic(Customizer.withDefaults())
            .exceptionHandling(handling -> handling.authenticationEntryPoint(delegatingEntryPoint))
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
    @Order(2)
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
     * Admin user details service for /manage/** authentication.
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
