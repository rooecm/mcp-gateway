package com.mcpgateway.common.port;

import com.mcpgateway.entity.Tool;
import reactor.core.publisher.Mono;

public interface ToolRegistrationPort {
    Mono<Void> registerTool(Tool tool);
    Mono<Void> unregisterTool(String toolName);
    Mono<Void> reregisterTool(Tool tool, String oldToolName);
}
