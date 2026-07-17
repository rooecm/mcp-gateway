package com.mcpgateway.mcp.tool.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcpgateway.common.util.CryptoUtils;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolMcpNative;
import com.mcpgateway.gateway.client.McpUpstreamClient;
import com.mcpgateway.gateway.model.ToolExecutionResult;
import com.mcpgateway.repository.ToolMcpNativeRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Base64;
import java.util.Map;

/**
 * {@link ToolHandler} implementation for MCP_NATIVE-protocol tools.
 * <p>
 * Resolves the tool's MCP-native configuration from the database, applies
 * backend authentication, and delegates the upstream call to
 * {@link McpUpstreamClient}. The request is protected with Resilience4j
 * circuit-breaker, retry, and timeout.
 */
@Component
public class McpNativeToolHandler implements ToolHandler {

    private final ToolMcpNativeRepository toolMcpNativeRepository;
    private final McpUpstreamClient mcpUpstreamClient;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final CryptoUtils cryptoUtils;
    private final ObjectMapper objectMapper;

    /**
     * Constructs the handler with all required dependencies.
     *
     * @param toolMcpNativeRepository repository for MCP-native tool configurations
     * @param mcpUpstreamClient      JSON-RPC client for upstream MCP calls
     * @param circuitBreakerRegistry  Resilience4j circuit-breaker registry
     * @param retryRegistry           Resilience4j retry registry
     * @param cryptoUtils            AES-256-GCM decryption utility
     * @param objectMapper           Jackson ObjectMapper for auth-config parsing
     */
    public McpNativeToolHandler(ToolMcpNativeRepository toolMcpNativeRepository,
                                McpUpstreamClient mcpUpstreamClient,
                                CircuitBreakerRegistry circuitBreakerRegistry,
                                RetryRegistry retryRegistry,
                                CryptoUtils cryptoUtils,
                                ObjectMapper objectMapper) {
        this.toolMcpNativeRepository = toolMcpNativeRepository;
        this.mcpUpstreamClient = mcpUpstreamClient;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.retryRegistry = retryRegistry;
        this.cryptoUtils = cryptoUtils;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getProtocol() {
        return "MCP_NATIVE";
    }

    @Override
    public Mono<ToolExecutionResult> execute(Tool tool, Map<String, Object> arguments) {
        long startTime = System.currentTimeMillis();

        return toolMcpNativeRepository.findByToolId(tool.getId())
                .flatMap(toolMcpNative -> {
                    try {
                        return executeWithResilience(tool, toolMcpNative, arguments, startTime);
                    } catch (Exception e) {
                        long duration = System.currentTimeMillis() - startTime;
                        return Mono.just(ToolExecutionResult.failed(
                                "Failed to prepare MCP_NATIVE request: " + e.getMessage(), duration));
                    }
                })
                .switchIfEmpty(Mono.defer(() -> {
                    long duration = System.currentTimeMillis() - startTime;
                    return Mono.just(ToolExecutionResult.failed(
                            "MCP_NATIVE config not found for tool id=" + tool.getId(), duration));
                }));
    }

    /**
     * Applies backend auth and executes the upstream call with Resilience4j.
     */
    private Mono<ToolExecutionResult> executeWithResilience(Tool tool, ToolMcpNative toolMcpNative,
                                                            Map<String, Object> arguments,
                                                            long startTime) throws Exception {

        // --- 1. Backend authentication ---
        MultiValueMap<String, String> headers = new LinkedMultiValueMap<>();
        applyBackendAuth(toolMcpNative, headers);

        // --- 2. Resilience4j + execute ---
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("tool_" + tool.getId());
        Retry retry = retryRegistry.retry("tool_" + tool.getId());
        Duration timeout = Duration.ofMillis(
                tool.getTimeoutMs() != null ? tool.getTimeoutMs() : 30000);

        return mcpUpstreamClient.callUpstreamTool(
                        toolMcpNative.getEndpoint(),
                        toolMcpNative.getTransport(),
                        toolMcpNative.getUpstreamToolName(),
                        arguments,
                        headers)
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
     * Decrypts the backend auth config and adds the appropriate auth header(s).
     *
     * @param toolMcpNative the MCP-native tool configuration
     * @param headers      the headers map to augment
     */
    private void applyBackendAuth(ToolMcpNative toolMcpNative, MultiValueMap<String, String> headers)
            throws Exception {
        String authType = toolMcpNative.getBackendAuthType();
        String authConfig = toolMcpNative.getBackendAuthConfig();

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
}
