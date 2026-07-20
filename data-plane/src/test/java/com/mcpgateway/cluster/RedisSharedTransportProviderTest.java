package com.mcpgateway.cluster;

import io.modelcontextprotocol.spec.McpStreamableServerSession;
import io.modelcontextprotocol.spec.ProtocolVersions;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisSharedTransportProviderTest {

    @Test
    void delegatesSdkLifecycleToSessionManager() {
        RedisSharedSessionManager sessionManager = mock(RedisSharedSessionManager.class);
        McpStreamableServerSession.Factory factory = mock(McpStreamableServerSession.Factory.class);
        when(sessionManager.notifyClients("tools/list_changed", null)).thenReturn(Mono.empty());
        when(sessionManager.closeGracefully()).thenReturn(Mono.empty());

        RedisSharedTransportProvider provider = RedisSharedTransportProvider.builder()
                .sessionManager(sessionManager)
                .build();

        assertThat(provider.protocolVersions()).containsExactly(
                ProtocolVersions.MCP_2024_11_05,
                ProtocolVersions.MCP_2025_03_26,
                ProtocolVersions.MCP_2025_06_18);

        provider.setSessionFactory(factory);
        StepVerifier.create(provider.notifyClients("tools/list_changed", null)).verifyComplete();
        StepVerifier.create(provider.closeGracefully()).verifyComplete();

        verify(sessionManager).setSessionFactory(factory);
        verify(sessionManager).notifyClients("tools/list_changed", null);
        verify(sessionManager).closeGracefully();
    }
}
