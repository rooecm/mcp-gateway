package com.mcpgateway.config;

import io.modelcontextprotocol.server.McpAsyncServer;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerTransportProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Phase 2 bootstrap: manually constructs the {@link McpAsyncServer} bean,
 * replacing Spring AI's {@code McpServerAutoConfiguration}.
 *
 * <h2>Construction chain</h2>
 * The chain below is a 1:1 reproduction of the auto-configuration's
 * {@code mcpAsyncServer} method, verified via bytecode decompilation of
 * {@code spring-ai-autoconfigure-mcp-server-common-1.1.2.jar}:
 * <ol>
 *   <li>{@code McpServer.async(transportProvider)} &rarr; builder</li>
 *   <li>{@code serverInfo(name, version)}</li>
 *   <li>Build {@link McpSchema.ServerCapabilities} from capability flags
 *       and change-notification flags</li>
 *   <li>Add initial tool specs (if any) via {@code tools(List)}</li>
 *   <li>{@code capabilities(...)} &rarr; {@code requestTimeout(...)} &rarr;
 *       {@code build()}</li>
 * </ol>
 *
 * <h2>Defaults</h2>
 * All capability flags default to {@code true}, matching the Spring AI
 * {@code McpServerProperties.Capabilities} defaults (verified by decompilation:
 * tool, resource, prompt and completion are all initialised to {@code iconst_1}).
 * The request timeout defaults to 20 seconds, matching
 * {@code McpServerProperties} (verified: {@code Duration.ofSeconds(20)}).
 *
 * <h2>McpJsonMapper</h2>
 * The {@code McpJsonMapper} is intentionally <em>not</em> set on the builder.
 * The auto-configuration does not set it either; the SDK resolves the default
 * implementation via SPI ({@code McpJsonMapper.getDefault()}) from the
 * {@code mcp-json-jackson2} artifact on the classpath (transitively provided
 * by {@code io.modelcontextprotocol.sdk:mcp}). This is the same mechanism
 * already used by {@code ClusterTransportConfig}.
 *
 * <h2>Circular dependency</h2>
 * Tool specs are injected via {@link ObjectProvider} to break the potential
 * circular dependency between the {@code McpAsyncServer} bean and the
 * {@code List<AsyncToolSpecification>} bean (produced by
 * {@code SdkToolSpecificationConverter} from {@code List<ToolRegistration>}).
 * The {@code @Lazy} guard on the {@code McpAsyncServer} injection point in
 * {@code SdkToolServerConfig} handles the reverse edge
 * ({@code ToolServerPort} &rarr; {@code McpAsyncServer}).
 */
@Configuration
public class McpServerBootstrap {

    private static final Logger log = LoggerFactory.getLogger(McpServerBootstrap.class);

    /**
     * Manually builds the {@link McpAsyncServer} bean, replacing Spring AI's
     * {@code McpServerAutoConfiguration.mcpAsyncServer(...)}.
     *
     * @param transportProvider          the streamable transport provider
     *                                   ({@code RedisSharedTransportProvider} from
     *                                   {@code ClusterTransportConfig})
     * @param toolSpecsProvider          tool specifications from
     *                                   {@code SdkToolSpecificationConverter}
     *                                   (wrapped in {@link ObjectProvider} to avoid
     *                                   circular dependency)
     * @param serverName                 server name (default: {@code mcp-gateway})
     * @param serverVersion              server version (default: {@code 0.1.0})
     * @param toolCapability             whether tool capability is enabled (default: {@code true})
     * @param resourceCapability         whether resource capability is enabled (default: {@code true})
     * @param promptCapability           whether prompt capability is enabled (default: {@code true})
     * @param completionCapability       whether completion capability is enabled (default: {@code true})
     * @param toolChangeNotification     tool list-changed flag (default: {@code true})
     * @param resourceChangeNotification resource subscribe flag (default: {@code true})
     * @param promptChangeNotification   prompt list-changed flag (default: {@code true})
     * @param requestTimeout             request timeout (default: {@code 20s}, matching
     *                                   the Spring AI {@code McpServerProperties} default)
     * @return the MCP async server
     */
    @Bean
    @SuppressWarnings("PMD.ExcessiveParameterList")
    public McpAsyncServer mcpAsyncServer(
            McpStreamableServerTransportProvider transportProvider,
            ObjectProvider<List<McpServerFeatures.AsyncToolSpecification>> toolSpecsProvider,
            @Value("${mcp.gateway.server.name:mcp-gateway}") String serverName,
            @Value("${mcp.gateway.server.version:0.1.0}") String serverVersion,
            @Value("${mcp.gateway.server.capabilities.tool:true}") boolean toolCapability,
            @Value("${mcp.gateway.server.capabilities.resource:true}") boolean resourceCapability,
            @Value("${mcp.gateway.server.capabilities.prompt:true}") boolean promptCapability,
            @Value("${mcp.gateway.server.capabilities.completion:true}") boolean completionCapability,
            @Value("${mcp.gateway.server.tool-change-notification:true}") boolean toolChangeNotification,
            @Value("${mcp.gateway.server.resource-change-notification:true}") boolean resourceChangeNotification,
            @Value("${mcp.gateway.server.prompt-change-notification:true}") boolean promptChangeNotification,
            @Value("${mcp.gateway.server.request-timeout:20s}") Duration requestTimeout) {

        log.info("Building McpAsyncServer (name={}, version={})", serverName, serverVersion);

        // --- 1. Create builder from transport provider ---
        McpServer.AsyncSpecification<?> spec = McpServer.async(transportProvider);
        spec.serverInfo(serverName, serverVersion);

        McpSchema.ServerCapabilities.Builder capabilitiesBuilder =
                McpSchema.ServerCapabilities.builder();

        // --- 2. Tool capabilities ---
        if (toolCapability) {
            log.info("Enabling tool capabilities (toolChangeNotification={})", toolChangeNotification);
            capabilitiesBuilder.tools(toolChangeNotification);

            // Flatten ObjectProvider (handles multiple List beans, matching auto-config)
            List<McpServerFeatures.AsyncToolSpecification> tools =
                    new ArrayList<>(toolSpecsProvider.stream()
                            .flatMap(List::stream)
                            .toList());
            if (!tools.isEmpty()) {
                spec.tools(tools);
                log.info("Registered {} initial tool(s)", tools.size());
            }
        }

        // --- 3. Resource capabilities ---
        // resources(listChanged=false, subscribe=resourceChangeNotification)
        // — matches auto-config which always passes false for the first arg
        if (resourceCapability) {
            log.info("Enabling resource capabilities (resourceChangeNotification={})",
                    resourceChangeNotification);
            capabilitiesBuilder.resources(false, resourceChangeNotification);
        }

        // --- 4. Prompt capabilities ---
        if (promptCapability) {
            log.info("Enabling prompt capabilities (promptChangeNotification={})",
                    promptChangeNotification);
            capabilitiesBuilder.prompts(promptChangeNotification);
        }

        // --- 5. Completion capabilities ---
        if (completionCapability) {
            log.info("Enabling completion capabilities");
            capabilitiesBuilder.completions();
        }

        // --- 6. Finalise builder ---
        spec.capabilities(capabilitiesBuilder.build());
        // requestTimeout: defaults to 20s via @Value, matching McpServerProperties.
        // The builder setter rejects null (Assert.notNull), so we always set it.
        spec.requestTimeout(requestTimeout);

        McpAsyncServer server = spec.build();
        log.info("McpAsyncServer built successfully");
        return server;
    }
}
