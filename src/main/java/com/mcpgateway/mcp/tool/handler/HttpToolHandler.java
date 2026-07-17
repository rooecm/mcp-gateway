package com.mcpgateway.mcp.tool.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.common.util.CryptoUtils;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolHttp;
import com.mcpgateway.entity.ToolParamMapping;
import com.mcpgateway.gateway.client.BackendHttpClient;
import com.mcpgateway.gateway.model.ToolExecutionResult;
import com.mcpgateway.repository.ToolHttpRepository;
import com.mcpgateway.repository.ToolParamMappingRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * {@link ToolHandler} implementation for HTTP-protocol tools.
 * <p>
 * Resolves the tool's HTTP configuration and parameter mappings from the
 * database, distributes incoming MCP arguments into path variables, query
 * params, headers, and body fields based on the configured
 * {@code param_location}, applies backend authentication, and executes the
 * request with Resilience4j circuit-breaker, retry, and timeout protection.
 */
@Component
public class HttpToolHandler implements ToolHandler {

    private final ToolHttpRepository toolHttpRepository;
    private final ToolParamMappingRepository paramMappingRepository;
    private final BackendHttpClient backendHttpClient;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final CryptoUtils cryptoUtils;
    private final ObjectMapper objectMapper;

    /**
     * Constructs the handler with all required dependencies.
     *
     * @param toolHttpRepository     repository for HTTP tool configurations
     * @param paramMappingRepository repository for parameter mappings
     * @param backendHttpClient      WebClient-based HTTP client
     * @param circuitBreakerRegistry Resilience4j circuit-breaker registry
     * @param retryRegistry          Resilience4j retry registry
     * @param cryptoUtils           AES-256-GCM decryption utility
     * @param objectMapper          Jackson ObjectMapper for auth-config parsing
     */
    public HttpToolHandler(ToolHttpRepository toolHttpRepository,
                           ToolParamMappingRepository paramMappingRepository,
                           BackendHttpClient backendHttpClient,
                           CircuitBreakerRegistry circuitBreakerRegistry,
                           RetryRegistry retryRegistry,
                           CryptoUtils cryptoUtils,
                           ObjectMapper objectMapper) {
        this.toolHttpRepository = toolHttpRepository;
        this.paramMappingRepository = paramMappingRepository;
        this.backendHttpClient = backendHttpClient;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.retryRegistry = retryRegistry;
        this.cryptoUtils = cryptoUtils;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getProtocol() {
        return "HTTP";
    }

    @Override
    public Mono<ToolExecutionResult> execute(Tool tool, Map<String, Object> arguments) {
        long startTime = System.currentTimeMillis();

        return toolHttpRepository.findByToolId(tool.getId())
                .flatMap(toolHttp ->
                        paramMappingRepository.findByToolId(tool.getId()).collectList()
                                .flatMap(mappings -> {
                                    try {
                                        return executeWithResilience(tool, toolHttp, mappings, arguments, startTime);
                                    } catch (Exception e) {
                                        long duration = System.currentTimeMillis() - startTime;
                                        return Mono.just(ToolExecutionResult.failed(
                                                "Failed to prepare HTTP request: " + e.getMessage(), duration));
                                    }
                                }))
                .switchIfEmpty(Mono.defer(() -> {
                    long duration = System.currentTimeMillis() - startTime;
                    return Mono.just(ToolExecutionResult.failed(
                            "HTTP config not found for tool id=" + tool.getId(), duration));
                }));
    }

    /**
     * Processes arguments, auth, and executes the request with Resilience4j.
     */
    private Mono<ToolExecutionResult> executeWithResilience(Tool tool, ToolHttp toolHttp,
                                                             List<ToolParamMapping> mappings,
                                                             Map<String, Object> arguments,
                                                             long startTime) throws Exception {

        // --- 1. Distribute arguments by param_location ---
        Map<String, String> pathVariables = new HashMap<>();
        MultiValueMap<String, String> queryParams = new LinkedMultiValueMap<>();
        MultiValueMap<String, String> headers = new LinkedMultiValueMap<>();
        Map<String, Object> bodyFields = new LinkedHashMap<>();

        Map<String, String> mcpToBackend = new HashMap<>();
        for (ToolParamMapping m : mappings) {
            if (m.getBackendParamName() != null) {
                mcpToBackend.put(m.getMcpParamName(), m.getBackendParamName());
            }
        }

        // Process supplied arguments
        if (arguments != null) {
            for (Map.Entry<String, Object> entry : arguments.entrySet()) {
                String mcpName = entry.getKey();
                Object value = entry.getValue();

                ToolParamMapping mapping = mappings.stream()
                        .filter(m -> mcpName.equals(m.getMcpParamName()))
                        .findFirst()
                        .orElse(null);

                if (mapping != null) {
                    String backendName = mapping.getBackendParamName() != null
                            ? mapping.getBackendParamName() : mcpName;
                    String location = mapping.getParamLocation();
                    String strValue = String.valueOf(value);

                    distributeParam(backendName, strValue, location,
                            pathVariables, queryParams, headers, bodyFields, value);
                } else {
                    // No mapping found → default to body
                    bodyFields.put(mcpName, value);
                }
            }
        }

        // Process default values for params not supplied
        for (ToolParamMapping mapping : mappings) {
            if (mapping.getDefaultValue() != null
                    && (arguments == null || !arguments.containsKey(mapping.getMcpParamName()))) {
                String backendName = mapping.getBackendParamName() != null
                        ? mapping.getBackendParamName() : mapping.getMcpParamName();
                String location = mapping.getParamLocation();
                String strValue = mapping.getDefaultValue();

                distributeParam(backendName, strValue, location,
                        pathVariables, queryParams, headers, bodyFields, strValue);
            }
        }

        // --- 2. Resolve path variables in endpoint ---
        String finalEndpoint = toolHttp.getEndpoint();
        for (Map.Entry<String, String> entry : pathVariables.entrySet()) {
            finalEndpoint = finalEndpoint.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        // --- 3. Backend authentication ---
        applyBackendAuth(toolHttp, headers);

        // --- 4. Resilience4j + execute ---
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("tool_" + tool.getId());
        Retry retry = retryRegistry.retry("tool_" + tool.getId());
        Duration timeout = Duration.ofMillis(
                tool.getTimeoutMs() != null ? tool.getTimeoutMs() : 10000);

        Object body = bodyFields.isEmpty() ? null : bodyFields;

        return backendHttpClient.executeRequest(
                        finalEndpoint, toolHttp.getHttpMethod(), queryParams, headers, body)
                .transformDeferred(CircuitBreakerOperator.of(cb))
                .transformDeferred(RetryOperator.of(retry))
                .timeout(timeout)
                .map(responseBody -> ToolExecutionResult.success(
                        responseBody, System.currentTimeMillis() - startTime))
                .onErrorResume(e -> {
                    long duration = System.currentTimeMillis() - startTime;
                    String errorMsg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    return Mono.just(ToolExecutionResult.failed(errorMsg, duration));
                });
    }

    /**
     * Distributes a parameter value to the appropriate collection based on its
     * {@code param_location}.
     */
    private void distributeParam(String backendName, String strValue, String location,
                                 Map<String, String> pathVariables,
                                 MultiValueMap<String, String> queryParams,
                                 MultiValueMap<String, String> headers,
                                 Map<String, Object> bodyFields,
                                 Object originalValue) {
        if (location == null) {
            bodyFields.put(backendName, originalValue);
        } else switch (location.toLowerCase()) {
            case "path" -> pathVariables.put(backendName, strValue);
            case "query" -> queryParams.add(backendName, strValue);
            case "header" -> headers.add(backendName, strValue);
            default -> bodyFields.put(backendName, originalValue);
        }
    }

    /**
     * Decrypts the backend auth config and adds the appropriate auth header(s).
     *
     * @param toolHttp the HTTP tool configuration
     * @param headers  the headers map to augment
     */
    private void applyBackendAuth(ToolHttp toolHttp, MultiValueMap<String, String> headers) throws Exception {
        String authType = toolHttp.getBackendAuthType();
        String authConfig = toolHttp.getBackendAuthConfig();

        if (authType == null || "NONE".equalsIgnoreCase(authType) || authConfig == null) {
            return;
        }

        String decrypted = cryptoUtils.decrypt(authConfig);
        JsonNode configNode = objectMapper.readTree(decrypted);

        switch (authType.toUpperCase()) {
            case "BEARER" -> {
                String token = configNode.path("token").asText();
                headers.add("Authorization", "Bearer " + token);
            }
            case "BASIC" -> {
                String username = configNode.path("username").asText();
                String password = configNode.path("password").asText();
                String credentials = Base64.getEncoder()
                        .encodeToString((username + ":" + password).getBytes());
                headers.add("Authorization", "Basic " + credentials);
            }
            case "API_KEY" -> {
                String headerName = configNode.path("header_name").asText();
                if (headerName.isBlank()) {
                    headerName = "X-API-Key";
                }
                String value = configNode.path("value").asText();
                headers.add(headerName, value);
            }
            default -> {
                // Unknown auth type — skip
            }
        }
    }

    /**
     * Determines whether an exception represents a network-level error that is
     * worth retrying.
     * <p>
     * Checks for:
     * <ul>
     *   <li>{@link IOException} (connection refused, socket timeout, etc.)</li>
     *   <li>{@link TimeoutException} (Reactor {@code .timeout()} signal)</li>
     *   <li>{@link WebClientResponseException} with 5xx status</li>
     * </ul>
     * The cause chain is traversed recursively.
     *
     * @param throwable the exception to test
     * @return {@code true} if the exception is a retriable network error
     */
    public static boolean isNetworkError(Throwable throwable) {
        if (throwable == null) {
            return false;
        }

        // IO errors (connection refused, socket timeout, etc.)
        if (throwable instanceof IOException) {
            return true;
        }

        // Timeout (Reactor .timeout() throws java.util.concurrent.TimeoutException)
        if (throwable instanceof TimeoutException) {
            return true;
        }

        // HTTP 5xx server errors
        if (throwable instanceof WebClientResponseException wce) {
            return wce.getStatusCode().is5xxServerError();
        }

        // Recursively check the cause chain
        Throwable cause = throwable.getCause();
        if (cause != null && cause != throwable) {
            return isNetworkError(cause);
        }

        return false;
    }
}
