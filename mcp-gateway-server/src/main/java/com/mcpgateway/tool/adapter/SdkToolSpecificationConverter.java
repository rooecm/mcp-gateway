package com.mcpgateway.tool.adapter;

import com.mcpgateway.common.protocol.ToolRegistration;
import io.modelcontextprotocol.server.McpServerFeatures;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Bridges domain {@link ToolRegistration} to the MCP SDK, converting domain
 * tool registrations to SDK async tool specifications. All SDK type
 * construction is isolated in the adapter sub-package.
 * <p>
 * In Phase 2, the consumer changed from Spring AI auto-config to the manual
 * {@code McpServerBootstrap}, but this converter remains necessary to isolate
 * SDK type construction from business code.
 */
@Configuration
public class SdkToolSpecificationConverter {

    private static final Logger log = LoggerFactory.getLogger(SdkToolSpecificationConverter.class);

    /**
     * Converts domain tool registrations to SDK async tool specifications.
     *
     * @param registrations the domain-level tool registrations (from
     *                      {@code DatabaseToolSpecificationProvider})
     * @return a list of SDK async tool specifications for {@code McpServerBootstrap}
     */
    @Bean
    public List<McpServerFeatures.AsyncToolSpecification> sdkToolSpecifications(
            List<ToolRegistration> registrations) {

        if (registrations == null || registrations.isEmpty()) {
            log.info("No tool registrations to convert — returning empty SDK spec list");
            return List.of();
        }

        log.info("Converting {} tool registration(s) to SDK specifications", registrations.size());

        return registrations.stream()
                .map(reg -> SdkToolServerAdapter.toAsyncToolSpecification(
                        reg.definition(), reg.handler()))
                .toList();
    }
}
