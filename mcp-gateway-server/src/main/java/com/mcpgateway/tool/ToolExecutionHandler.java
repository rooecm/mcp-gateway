package com.mcpgateway.tool;

import com.mcpgateway.entity.Tool;
import com.mcpgateway.entity.ToolInvocationLog;
import com.mcpgateway.tool.handler.ToolHandler;
import com.mcpgateway.repository.ToolInvocationLogRepository;
import com.mcpgateway.security.context.ApiKeySecurityContext;
import com.mcpgateway.security.policy.PolicyEvaluationContext;
import com.mcpgateway.security.policy.ReactiveSecurityPolicyEvaluator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Central execution dispatcher for MCP tool invocations.
 * <p>
 * Coordinates authorization (collection access), security policy evaluation,
 * and protocol-specific handler dispatch. Each invocation is asynchronously
 * logged to {@code tool_invocation_logs} on a fire-and-forget basis so that
 * the response latency is not affected.
 */
@Component
public class ToolExecutionHandler {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutionHandler.class);

    private final Map<String, ToolHandler> handlers;
    private final ReactiveSecurityPolicyEvaluator policyEvaluator;
    private final ToolInvocationLogRepository logRepository;

    /**
     * Constructs the dispatcher, collecting all {@link ToolHandler} beans into
     * a map keyed by their {@link ToolHandler#getProtocol()} value.
     *
     * @param handlerList    all Spring-managed {@code ToolHandler} beans
     * @param policyEvaluator the reactive security policy evaluator
     * @param logRepository   the repository for invocation audit logs
     */
    public ToolExecutionHandler(List<ToolHandler> handlerList,
                                ReactiveSecurityPolicyEvaluator policyEvaluator,
                                ToolInvocationLogRepository logRepository) {
        this.handlers = handlerList.stream()
                .collect(Collectors.toMap(ToolHandler::getProtocol, Function.identity()));
        this.policyEvaluator = policyEvaluator;
        this.logRepository = logRepository;
    }

    /**
     * Executes a tool invocation with full authorization and policy checks.
     *
     * @param tool            the tool entity to execute
     * @param arguments       the MCP input arguments
     * @param securityContext the authenticated security context
     * @return a {@link Mono} emitting the execution result
     */
    public Mono<ToolExecutionResult> execute(Tool tool, Map<String, Object> arguments,
                                              ApiKeySecurityContext securityContext) {
        long startTime = System.currentTimeMillis();

        // --- 1. Authorization check: collection access (many-to-many) ---
        Set<Long> toolCollectionIds = tool.getCollectionIds();
        if (toolCollectionIds == null || toolCollectionIds.isEmpty()) {
            long duration = System.currentTimeMillis() - startTime;
            String error = "Unauthorized: tool '" + tool.getName()
                    + "' is not assigned to any collection";
            logInvocation(tool, securityContext, "DENIED", error, duration);
            return Mono.just(ToolExecutionResult.failed(error, duration));
        }
        if (Collections.disjoint(securityContext.getAuthorizedCollectionIds(), toolCollectionIds)) {
            long duration = System.currentTimeMillis() - startTime;
            String error = "Unauthorized: no authorized collection for client "
                    + securityContext.getClientId() + " on tool '" + tool.getName() + "'";
            logInvocation(tool, securityContext, "DENIED", error, duration);
            return Mono.just(ToolExecutionResult.failed(error, duration));
        }

        // --- 2. Security policy evaluation ---
        PolicyEvaluationContext policyContext = new PolicyEvaluationContext(
                securityContext.getApiKeyId(),
                securityContext.getClientId(),
                tool.getId(),
                tool.getName(),
                tool.getProtocol(),
                null
        );

        return policyEvaluator.evaluate(policyContext)
                .flatMap(policyResult -> {
                    if (policyResult.isDenied()) {
                        long duration = System.currentTimeMillis() - startTime;
                        String error = "Policy denied: " + policyResult.reason();
                        logInvocation(tool, securityContext, "DENIED", error, duration);
                        return Mono.just(ToolExecutionResult.failed(error, duration));
                    }

                    // --- 3. Dispatch to protocol handler ---
                    ToolHandler handler = handlers.get(tool.getProtocol());
                    if (handler == null) {
                        long duration = System.currentTimeMillis() - startTime;
                        String error = "Unsupported protocol: " + tool.getProtocol();
                        logInvocation(tool, securityContext, "FAILED", error, duration);
                        return Mono.just(ToolExecutionResult.failed(error, duration));
                    }

                    return handler.execute(tool, arguments)
                            .doOnSuccess(result -> {
                                long duration = System.currentTimeMillis() - startTime;
                                String status = result.isSuccess() ? "SUCCESS" : "FAILED";
                                String error = result.isSuccess() ? null : result.getError();
                                logInvocation(tool, securityContext, status, error, duration);
                            })
                            .doOnError(e -> {
                                long duration = System.currentTimeMillis() - startTime;
                                logInvocation(tool, securityContext, "ERROR", e.getMessage(), duration);
                            });
                });
    }

    /**
     * Asynchronously persists an invocation audit log entry (fire-and-forget).
     *
     * @param tool            the tool that was invoked
     * @param securityContext the security context of the caller
     * @param status          the execution status (SUCCESS, FAILED, DENIED, ERROR)
     * @param errorMessage    the error message, or {@code null} on success
     * @param durationMs      the execution duration in milliseconds
     */
    private void logInvocation(Tool tool, ApiKeySecurityContext securityContext,
                               String status, String errorMessage, long durationMs) {
        try {
            ToolInvocationLog logEntry = new ToolInvocationLog();
            logEntry.setApiKeyId(securityContext.getApiKeyId());
            logEntry.setClientId(securityContext.getClientId());
            logEntry.setToolId(tool.getId());
            logEntry.setToolName(tool.getName());
            logEntry.setProtocol(tool.getProtocol());
            logEntry.setStatus(status);
            logEntry.setErrorMessage(errorMessage);
            logEntry.setDurationMs((int) durationMs);
            logEntry.setRequestIp(null);
            logEntry.setInvokedAt(LocalDateTime.now());

            logRepository.save(logEntry).subscribe(
                    saved -> { },
                    err -> log.warn("Failed to persist invocation log for tool {}: {}",
                            tool.getName(), err.getMessage())
            );
        } catch (Exception e) {
            log.warn("Failed to create invocation log entry for tool {}: {}",
                    tool.getName(), e.getMessage());
        }
    }
}
