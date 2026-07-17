package com.mcpgateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Provides a pre-configured {@link WebClient.Builder} bean.
 * <p>
 * Defaults:
 * <ul>
 *   <li>{@code Accept: application/json} header on all requests</li>
 *   <li>16&nbsp;MB in-memory buffer (to handle large upstream payloads)</li>
 * </ul>
 */
@Configuration
public class WebClientConfig {

    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder()
                .defaultHeader("Accept", "application/json")
                .codecs(configurer -> configurer.defaultCodecs()
                        .maxInMemorySize(16 * 1024 * 1024)); // 16 MB
    }
}
