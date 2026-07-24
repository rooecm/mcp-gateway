package com.mcpgateway.session;

import com.mcpgateway.sync.ClusterNodeId;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisSharedSessionManagerTest {

    private RedisSessionRegistry sessionRegistry;
    private ClusterNodeId clusterNodeId;
    private RedisSharedSessionManager sessionManager;

    @BeforeEach
    void setUp() {
        sessionRegistry = mock(RedisSessionRegistry.class);
        clusterNodeId = mock(ClusterNodeId.class);
        when(clusterNodeId.getNodeId()).thenReturn("node-1");
        sessionManager = new RedisSharedSessionManager(sessionRegistry, clusterNodeId);
    }

    @Test
    void initializesAndRegistersSession() {
        McpStreamableServerSession session = mock(McpStreamableServerSession.class);
        McpStreamableServerSession.Factory factory = mock(McpStreamableServerSession.Factory.class);
        McpSchema.InitializeRequest request = initializeRequest();
        McpSchema.InitializeResult result = initializeResult();

        when(session.getId()).thenReturn("session-1");
        when(factory.startSession(request)).thenReturn(
                new McpStreamableServerSession.McpStreamableServerSessionInit(session, Mono.just(result)));
        when(sessionRegistry.register("session-1")).thenReturn(Mono.just(true));
        sessionManager.setSessionFactory(factory);

        StepVerifier.create(sessionManager.initialize(request))
                .assertNext(initialized -> {
                    assertThat(initialized.sessionId()).isEqualTo("session-1");
                    assertThat(initialized.result()).isSameAs(result);
                })
                .verifyComplete();

        assertThat(sessionManager.findSession("session-1")).contains(session);
        verify(sessionRegistry).register("session-1");
    }

    @Test
    void deletesSessionBeforeRemovingLocalReference() {
        McpStreamableServerSession session = initializeSession("session-1");
        when(session.delete()).thenReturn(Mono.empty());
        when(sessionRegistry.remove("session-1")).thenReturn(Mono.just(true));

        StepVerifier.create(sessionManager.deleteSession("session-1"))
                .expectNext(true)
                .verifyComplete();

        InOrder order = inOrder(session, sessionRegistry);
        order.verify(session).delete();
        order.verify(sessionRegistry).remove("session-1");
        assertThat(sessionManager.findSession("session-1")).isEmpty();
    }

    @Test
    void isolatesNotificationFailureAndClosesRemainingSessions() {
        McpStreamableServerSession first = initializeSession("session-1");
        McpStreamableServerSession second = initializeSession("session-2");
        when(first.sendNotification("tools/list_changed", null))
                .thenReturn(Mono.error(new IllegalStateException("disconnected")));
        when(second.sendNotification("tools/list_changed", null)).thenReturn(Mono.empty());
        when(first.closeGracefully()).thenReturn(Mono.empty());
        when(second.closeGracefully()).thenReturn(Mono.empty());
        when(sessionRegistry.remove("session-1")).thenReturn(Mono.just(true));
        when(sessionRegistry.remove("session-2")).thenReturn(Mono.just(true));

        StepVerifier.create(sessionManager.notifyClients("tools/list_changed", null)).verifyComplete();
        StepVerifier.create(sessionManager.closeGracefully()).verifyComplete();

        assertThat(sessionManager.isClosing()).isTrue();
        assertThat(sessionManager.findSession("session-1")).isEmpty();
        assertThat(sessionManager.findSession("session-2")).isEmpty();
        verify(second).sendNotification("tools/list_changed", null);
        verify(first).closeGracefully();
        verify(second).closeGracefully();
        verify(sessionRegistry).remove("session-1");
        verify(sessionRegistry).remove("session-2");
    }

    private McpStreamableServerSession initializeSession(String sessionId) {
        McpStreamableServerSession session = mock(McpStreamableServerSession.class);
        McpStreamableServerSession.Factory factory = mock(McpStreamableServerSession.Factory.class);
        McpSchema.InitializeRequest request = initializeRequest();
        when(session.getId()).thenReturn(sessionId);
        when(factory.startSession(request)).thenReturn(
                new McpStreamableServerSession.McpStreamableServerSessionInit(
                        session, Mono.just(initializeResult())));
        when(sessionRegistry.register(sessionId)).thenReturn(Mono.just(true));
        sessionManager.setSessionFactory(factory);
        sessionManager.initialize(request).block();
        return session;
    }

    private McpSchema.InitializeRequest initializeRequest() {
        return new McpSchema.InitializeRequest(
                "2025-03-26",
                new McpSchema.ClientCapabilities(null, null, null, null),
                new McpSchema.Implementation("client", "1.0"));
    }

    private McpSchema.InitializeResult initializeResult() {
        return new McpSchema.InitializeResult(
                "2025-03-26",
                new McpSchema.ServerCapabilities(null, null, null, null, null, null),
                new McpSchema.Implementation("server", "1.0"),
                null);
    }
}
