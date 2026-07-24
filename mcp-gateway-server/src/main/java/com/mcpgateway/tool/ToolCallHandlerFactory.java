package com.mcpgateway.tool;

import com.mcpgateway.common.protocol.ToolCallHandler;
import com.mcpgateway.common.protocol.ToolCallRequest;
import com.mcpgateway.common.protocol.ToolCallResult;
import com.mcpgateway.entity.Tool;
import com.mcpgateway.security.manager.ApiKeyReactiveAuthenticationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Shared factory for creating domain-level {@link ToolCallHandler} instances.
 * <p>
 * Eliminates the duplicated call-handler logic that previously existed in both
 * {@code McpToolRegistrationService.buildCallHandler()} (L240-277) and
 * {@code DatabaseToolSpecificationProvider} (L124-156). The handler performs:
 * <ol>
 *   <li>API key validation (from {@link ToolCallRequest#apiKey()})</li>
 *   <li>Authentication via {@link ApiKeyReactiveAuthenticationManager}</li>
 *   <li>Execution via {@link ToolExecutionHandler}</li>
 *   <li>Result mapping to {@link ToolCallResult}</li>
 * </ol>
 * All authentication and execution semantics are preserved 1:1 from the
 * original code.
 */
@Component
public class ToolCallHandlerFactory {

    private static final Logger log = LoggerFactory.getLogger(ToolCallHandlerFactory.class);

    private final ToolExecutionHandler toolExecutionHandler;
    private final ApiKeyReactiveAuthenticationManager authManager;

    /**
     * Constructs the factory.
     *
     * @param toolExecutionHandler the central execution dispatcher
     * @param authManager          the API-key authentication manager
     */
    public ToolCallHandlerFactory(
            ToolExecutionHandler toolExecutionHandler,
            ApiKeyReactiveAuthenticationManager authManager) {
        this.toolExecutionHandler = toolExecutionHandler;
        this.authManager = authManager;
    }

    /**
     * Creates a {@link ToolCallHandler} for the given tool entity.
     * <p>
     * The returned handler captures the tool in a closure and performs
     * authentication, execution, and result mapping on each invocation.
     *
     * @param tool the tool entity to execute (captured by the handler closure)
     * @return a domain-level call handler
     */
    public ToolCallHandler create(Tool tool) {
        return (ToolCallRequest request) -> {
            // --- 1. Validate API key ---
            String apiKey = request.apiKey();
            if (apiKey == null || apiKey.isBlank()) {
                return Mono.just(ToolCallResult.error("Missing or invalid API key"));
            }

            // --- 2. Extract arguments (defensive — adapter guarantees non-null) ---
            final Map<String, Object> arguments =
                    request.arguments() != null ? request.arguments() : Map.of();

            // --- 3. Authenticate — Execute — Map result ---
            return authManager.authenticate(apiKey)
                    .flatMap(securityContext ->
                            toolExecutionHandler.execute(tool, arguments, securityContext))
                    .map(ToolCallHandlerFactory::toToolCallResult)
                    .onErrorResume(e -> {
                        log.error("Tool execution error for '{}': {}",
                                tool.getName(), e.getMessage(), e);
                        return Mono.just(ToolCallResult.error(
                                "Internal error: " + e.getMessage()));
                    });
        };
    }

    /**
     * Maps a {@link ToolExecutionResult} to a domain {@link ToolCallResult}.
     * <p>
     * Preserves the exact null-handling semantics of the original
     * {@code toCallToolResult} methods:
     * <ul>
     *   <li>Success: data defaults to {@code "{}"} if null</li>
     *   <li>Failure: error defaults to {@code "Unknown error"} if null</li>
     * </ul>
     *
     * @param result the execution result
     * @return the domain call result
     */
    private static ToolCallResult toToolCallResult(ToolExecutionResult result) {
        if (result.isSuccess()) {
            String data = result.getData() != null ? result.getData() : "{}";
            return ToolCallResult.success(data);
        } else {
            String error = result.getError() != null ? result.getError() : "Unknown error";
            return ToolCallResult.error(error);
        }
    }
}
