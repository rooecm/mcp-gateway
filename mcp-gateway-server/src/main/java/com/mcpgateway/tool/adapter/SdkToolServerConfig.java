package com.mcpgateway.tool.adapter;

import com.mcpgateway.common.port.ToolServerPort;
import io.modelcontextprotocol.server.McpAsyncServer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * Provides the {@link ToolServerPort} bean backed by {@link SdkToolServerAdapter}.
 * <p>
 * The {@code @Lazy} on {@link McpAsyncServer} preserves the circular-dependency
 * guard from the original {@code McpToolRegistrationService} constructor (L62),
 * preventing startup failure when the tool-spec bean and the MCP server depend
 * on each other.
 */
@Configuration
public class SdkToolServerConfig {

    /**
     * Creates the {@link ToolServerPort} bean.
     *
     * @param mcpAsyncServer the MCP async server (lazily injected to avoid
     *                       circular dependency with the tool-spec bean)
     * @return the SDK-backed tool server port
     */
    @Bean
    public ToolServerPort toolServerPort(@Lazy McpAsyncServer mcpAsyncServer) {
        return new SdkToolServerAdapter(mcpAsyncServer);
    }
}
