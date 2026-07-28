package com.mcpgateway.security.jwt;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Entry point for {@code /manage/**} authentication failures (invalid or
 * expired Bearer token, or missing credentials).
 * <p>
 * Per the Soybean Admin frontend contract it responds with HTTP 200 and the
 * {@code ApiResponse} envelope {@code {"code":"9999","msg":"token expired"}},
 * which triggers the frontend silent token-refresh flow instead of a browser
 * Basic-auth prompt.
 */
public class TokenExpiredServerAuthenticationEntryPoint implements ServerAuthenticationEntryPoint {

    private static final byte[] BODY =
            "{\"code\":\"9999\",\"msg\":\"token expired\",\"data\":null}"
                    .getBytes(StandardCharsets.UTF_8);

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(BODY)));
    }
}
