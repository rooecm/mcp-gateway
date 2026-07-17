package com.mcpgateway.config;

import com.mcpgateway.mcp.tool.handler.HttpToolHandler;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j configuration providing {@link CircuitBreakerRegistry} and
 * {@link RetryRegistry} beans.
 * <p>
 * Both registries are populated with default configurations sourced from
 * {@code mcp.gateway.resilience.*} properties. Individual tool handlers obtain
 * named circuit-breakers and retries from these registries (e.g.
 * {@code "tool_42"}), allowing per-tool isolation without explicit bean
 * declarations.
 */
@Configuration
public class ResilienceConfig {

    /**
     * Creates the circuit-breaker registry with a default configuration.
     *
     * @param failureRate the failure-rate threshold percentage (default 50)
     * @param waitMs      the wait duration in the open state in milliseconds (default 30000)
     * @return the configured circuit-breaker registry
     */
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry(
            @Value("${mcp.gateway.resilience.circuit-breaker-failure-rate:50}") float failureRate,
            @Value("${mcp.gateway.resilience.circuit-breaker-wait-duration-ms:30000}") long waitMs) {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .failureRateThreshold(failureRate)
                .waitDurationInOpenState(Duration.ofMillis(waitMs))
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .build());
    }

    /**
     * Creates the retry registry with a default configuration.
     * <p>
     * Retries are only attempted for network-level errors (IO, timeout,
     * 5xx HTTP responses) as determined by
     * {@link HttpToolHandler#isNetworkError(Throwable)}.
     *
     * @param maxRetries the maximum number of retry attempts (default 2)
     * @return the configured retry registry
     */
    @Bean
    public RetryRegistry retryRegistry(
            @Value("${mcp.gateway.resilience.retry-default:2}") int maxRetries) {
        return RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(maxRetries + 1)
                .retryOnException(HttpToolHandler::isNetworkError)
                .build());
    }
}
