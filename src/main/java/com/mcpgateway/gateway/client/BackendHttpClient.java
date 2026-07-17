package com.mcpgateway.gateway.client;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriBuilder;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Map;
import java.util.function.Function;

/**
 * WebClient-based HTTP client for executing backend requests on behalf of
 * HTTP-protocol tools.
 * <p>
 * Encapsulates request construction (method, query params, headers, body) and
 * response extraction. Error responses are surfaced as exceptions so that
 * Resilience4j operators in the calling handler can react appropriately.
 */
@Component
public class BackendHttpClient {

    private final WebClient webClient;

    /**
     * Constructs the client from the shared {@link WebClient.Builder} bean.
     *
     * @param webClientBuilder the pre-configured WebClient builder
     */
    public BackendHttpClient(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    /**
     * Executes an HTTP request and returns the response body as a string.
     *
     * @param url         the target URL (path variables already resolved)
     * @param method      the HTTP method (GET, POST, PUT, DELETE, PATCH)
     * @param queryParams query-string parameters (may be empty)
     * @param headers     request headers including any backend-auth headers
     * @param body        the request body (JSON-serializable object, or {@code null})
     * @return a {@link Mono} emitting the response body string
     */
    public Mono<String> executeRequest(String url, String method,
                                       MultiValueMap<String, String> queryParams,
                                       MultiValueMap<String, String> headers,
                                       Object body) {
        HttpMethod httpMethod = HttpMethod.valueOf(method.toUpperCase());

        Function<UriBuilder, URI> uriFunction = uriBuilder -> {
            URI baseUri = URI.create(url);
            uriBuilder.scheme(baseUri.getScheme());
            uriBuilder.host(baseUri.getHost());
            uriBuilder.port(baseUri.getPort());
            uriBuilder.path(baseUri.getPath());
            if (queryParams != null && !queryParams.isEmpty()) {
                queryParams.forEach(uriBuilder::queryParam);
            }
            return uriBuilder.build();
        };

        WebClient.RequestHeadersSpec<?> requestSpec;

        if (httpMethod == HttpMethod.GET || httpMethod == HttpMethod.DELETE) {
            requestSpec = webClient.method(httpMethod)
                    .uri(uriFunction);
        } else {
            // POST, PUT, PATCH — include body if present
            Object requestBody = (body != null) ? body : Map.of();
            requestSpec = webClient.method(httpMethod)
                    .uri(uriFunction)
                    .bodyValue(requestBody);
        }

        // Apply headers
        if (headers != null && !headers.isEmpty()) {
            requestSpec = headers.entrySet().stream()
                    .reduce(requestSpec,
                            (spec, entry) -> spec.header(entry.getKey(),
                                    entry.getValue().toArray(new String[0])),
                            (s1, s2) -> s1);
        }

        return requestSpec
                .retrieve()
                .bodyToMono(String.class);
    }
}
