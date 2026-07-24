package com.mcpgateway.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Micrometer actuator configuration.
 * <p>
 * Adds a common {@code application} tag to all metrics so they can be
 * filtered and grouped in Prometheus/Grafana.
 */
@Configuration
public class ActuatorConfig {

    /**
     * Registers common tags applied to every meter in the registry.
     *
     * @return a customizer that adds the {@code application=mcp-gateway} tag
     */
    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags() {
        return registry -> registry.config().commonTags("application", "mcp-gateway");
    }
}
