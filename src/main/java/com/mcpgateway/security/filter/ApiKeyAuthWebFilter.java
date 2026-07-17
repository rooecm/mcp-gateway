package com.mcpgateway.security.filter;

import com.mcpgateway.common.exception.ApiKeyInvalidException;
import com.mcpgateway.security.context.ApiKeySecurityContext;
import com.mcpgateway.security.manager.ApiKeyReactiveAuthenticationManager;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

import java.nio.charset.StandardCharsets;

/**
 * WebFilter that authenticates inbound requests to {@code /mcp/**} using the
 * {@code X-API-Key} header. On success, the {@link ApiKeySecurityContext} is
 * written into the Reactor Context so downstream handlers can access it.
 * <p>
 * Non-{@code /mcp} paths are passed through without authentication.
 */
@Component
public class ApiKeyAuthWebFilter implements WebFilter {

    private static final String MCP_PATH_PREFIX = "/mcp";
    private static final String API_KEY_HEADER = "X-API-Key";

    private final ApiKeyReactiveAuthenticationManager authenticationManager;

    public ApiKeyAuthWebFilter(ApiKeyReactiveAuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().pathWithinApplication().value();

        // Only intercept /mcp paths
        if (!path.startsWith(MCP_PATH_PREFIX)) {
            return chain.filter(exchange);
        }

        // Extract API key from header
        String apiKey = request.getHeaders().getFirst(API_KEY_HEADER);
        if (apiKey == null || apiKey.isBlank()) {
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                    "unauthorized", "Missing or empty API key");
        }

        // Authenticate — error handlers only catch exceptions from authenticate(),
        // not from the downstream chain.filter(exchange).
        return authenticationManager.authenticate(apiKey)
                .onErrorResume(ApiKeyInvalidException.class, e ->
                        writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                                "unauthorized", e.getMessage())
                                .then(Mono.<ApiKeySecurityContext>empty()))
                .onErrorResume(Exception.class, e ->
                        writeErrorResponse(exchange, HttpStatus.INTERNAL_SERVER_ERROR,
                                "internal_error", e.getMessage())
                                .then(Mono.<ApiKeySecurityContext>empty()))
                .flatMap(securityContext ->
                        chain.filter(exchange)
                                .contextWrite(Context.of("securityContext", securityContext)));
    }

    /**
     * Writes a JSON error response body and completes the exchange.
     *
     * @param exchange the current server exchange
     * @param status   the HTTP status to set
     * @param error    the error code string for the JSON body
     * @param message  the human-readable message
     * @return {@code Mono<Void>} that completes when the body is written
     */
    private Mono<Void> writeErrorResponse(ServerWebExchange exchange, HttpStatus status,
                                          String error, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = "{\"error\": \"" + error + "\", \"message\": \"" + escapeJson(message) + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /**
     * Escapes special characters for safe embedding inside a JSON string value.
     */
    private String escapeJson(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
