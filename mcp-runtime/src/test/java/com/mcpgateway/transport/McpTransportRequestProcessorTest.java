package com.mcpgateway.transport;

import com.mcpgateway.session.RedisSharedSessionManager;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpTransportRequestProcessorTest {

    private static final McpTransportContext CONTEXT = McpTransportContext.create(Map.of("apiKey", "test-key"));

    private RedisSharedSessionManager sessionManager;
    private McpTransportRequestProcessor processor;

    @BeforeEach
    void setUp() {
        sessionManager = mock(RedisSharedSessionManager.class);
        processor = new McpTransportRequestProcessor(McpJsonMapper.getDefault(), sessionManager, false);
    }

    @Test
    void rejectsInvalidAndSessionlessPostRequests() {
        StepVerifier.create(processor.processPostRequest("not-json", null, CONTEXT))
                .assertNext(result -> {
                    McpPostResult.Error error = (McpPostResult.Error) result;
                    assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.message()).isEqualTo("Invalid message format");
                })
                .verifyComplete();

        String notification = """
                {"jsonrpc":"2.0","method":"notifications/initialized"}
                """;
        StepVerifier.create(processor.processPostRequest(notification, null, CONTEXT))
                .assertNext(result -> assertThat(result)
                        .isEqualTo(new McpPostResult.Error(HttpStatus.BAD_REQUEST, "Session ID missing")))
                .verifyComplete();
    }

    @Test
    void initializesSessionAndReturnsSerializedResponse() {
        McpSchema.InitializeResult initializeResult = new McpSchema.InitializeResult(
                "2025-03-26",
                new McpSchema.ServerCapabilities(null, null, null, null, null, null),
                new McpSchema.Implementation("server", "1.0"),
                null);
        when(sessionManager.initialize(any())).thenReturn(Mono.just(
                new RedisSharedSessionManager.InitializedSession("session-1", initializeResult)));

        String body = """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{
                  "protocolVersion":"2025-03-26",
                  "capabilities":{},
                  "clientInfo":{"name":"client","version":"1.0"}
                }}
                """;

        StepVerifier.create(processor.processPostRequest(body, null, CONTEXT))
                .assertNext(result -> {
                    McpPostResult.InitializeSuccess success = (McpPostResult.InitializeSuccess) result;
                    assertThat(success.sessionId()).isEqualTo("session-1");
                    assertThat(success.jsonBody()).contains("\"jsonrpc\":\"2.0\"");
                    assertThat(success.jsonBody()).contains("\"id\":1");
                })
                .verifyComplete();
    }

    @Test
    void acceptsClientNotificationForExistingSession() {
        McpStreamableServerSession session = mock(McpStreamableServerSession.class);
        when(sessionManager.findSession("session-1")).thenReturn(Optional.of(session));
        when(session.accept(any(McpSchema.JSONRPCNotification.class))).thenReturn(Mono.empty());
        String body = """
                {"jsonrpc":"2.0","method":"notifications/initialized"}
                """;

        StepVerifier.create(processor.processPostRequest(body, "session-1", CONTEXT))
                .expectNext(new McpPostResult.Accepted())
                .verifyComplete();

        verify(session).accept(any(McpSchema.JSONRPCNotification.class));
    }

    @Test
    void acceptsClientResponseForExistingSession() {
        McpStreamableServerSession session = mock(McpStreamableServerSession.class);
        when(sessionManager.findSession("session-1")).thenReturn(Optional.of(session));
        when(session.accept(any(McpSchema.JSONRPCResponse.class))).thenReturn(Mono.empty());
        String body = """
                {"jsonrpc":"2.0","id":1,"result":{"ok":true}}
                """;

        StepVerifier.create(processor.processPostRequest(body, "session-1", CONTEXT))
                .expectNext(new McpPostResult.Accepted())
                .verifyComplete();

        verify(session).accept(any(McpSchema.JSONRPCResponse.class));
    }

    @Test
    void createsResponseAndListeningStreams() {
        McpStreamableServerSession session = mock(McpStreamableServerSession.class);
        McpStreamableServerSession.McpStreamableServerSessionStream listeningStream =
                mock(McpStreamableServerSession.McpStreamableServerSessionStream.class);
        when(sessionManager.findSession("session-1")).thenReturn(Optional.of(session));
        when(session.responseStream(any(McpSchema.JSONRPCRequest.class), any()))
                .thenReturn(Mono.empty());
        when(session.listeningStream(any())).thenReturn(listeningStream);
        String body = """
                {"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}
                """;

        McpPostResult postResult = processor.processPostRequest(body, "session-1", CONTEXT).block();
        assertThat(postResult).isInstanceOf(McpPostResult.SseStream.class);
        StepVerifier.create(((McpPostResult.SseStream) postResult).stream())
                .thenCancel()
                .verify();
        verify(session).responseStream(any(McpSchema.JSONRPCRequest.class), any());

        McpGetResult getResult = processor.processGetRequest("session-1", null, CONTEXT).block();
        assertThat(getResult).isInstanceOf(McpGetResult.SseStream.class);
        StepVerifier.create(((McpGetResult.SseStream) getResult).stream())
                .thenCancel()
                .verify();
        verify(session).listeningStream(any());
        verify(listeningStream).close();
    }

    @Test
    void replaysMessagesAsSseEvents() {
        McpStreamableServerSession session = mock(McpStreamableServerSession.class);
        McpSchema.JSONRPCNotification message = new McpSchema.JSONRPCNotification(
                McpSchema.JSONRPC_VERSION, "notifications/test", Map.of("value", 1));
        when(sessionManager.findSession("session-1")).thenReturn(Optional.of(session));
        when(session.replay("event-1")).thenReturn(Flux.just(message));

        StepVerifier.create(processor.processGetRequest("session-1", "event-1", CONTEXT))
                .assertNext(result -> {
                    McpGetResult.SseStream sse = (McpGetResult.SseStream) result;
                    StepVerifier.create(sse.stream())
                            .assertNext(event -> {
                                assertThat(event.event()).isEqualTo(SseSessionTransport.MESSAGE_EVENT_TYPE);
                                assertThat(event.data()).asString().contains("notifications/test");
                            })
                            .verifyComplete();
                })
                .verifyComplete();
    }

    @Test
    void appliesDeletePolicyAndMapsManagerOutcome() {
        McpTransportRequestProcessor disallowing =
                new McpTransportRequestProcessor(McpJsonMapper.getDefault(), sessionManager, true);
        StepVerifier.create(disallowing.processDeleteRequest("session-1", CONTEXT))
                .expectNext(new McpDeleteResult.MethodNotAllowed())
                .verifyComplete();

        when(sessionManager.deleteSession("session-1")).thenReturn(Mono.just(true));
        when(sessionManager.deleteSession("missing")).thenReturn(Mono.just(false));

        StepVerifier.create(processor.processDeleteRequest("session-1", CONTEXT))
                .expectNext(new McpDeleteResult.Ok())
                .verifyComplete();
        StepVerifier.create(processor.processDeleteRequest("missing", CONTEXT))
                .expectNext(new McpDeleteResult.NotFound())
                .verifyComplete();
    }

    @Test
    void rejectsRequestsWhileSessionManagerIsClosing() {
        when(sessionManager.isClosing()).thenReturn(true);

        StepVerifier.create(processor.processPostRequest("{}", null, CONTEXT))
                .expectNext(new McpPostResult.Error(
                        HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down"))
                .verifyComplete();
        StepVerifier.create(processor.processGetRequest("session-1", null, CONTEXT))
                .expectNext(new McpGetResult.Error(
                        HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down"))
                .verifyComplete();
        StepVerifier.create(processor.processDeleteRequest("session-1", CONTEXT))
                .expectNext(new McpDeleteResult.Error(
                        HttpStatus.SERVICE_UNAVAILABLE, "Server is shutting down"))
                .verifyComplete();
    }
}
