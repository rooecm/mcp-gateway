package com.mcpgateway.transport;

import com.mcpgateway.transport.McpDeleteResult;
import com.mcpgateway.transport.McpGetResult;
import com.mcpgateway.transport.McpPostResult;
import com.mcpgateway.transport.McpTransportRequestProcessor;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.HttpHeaders;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class McpControllerTest {

    private McpTransportRequestProcessor requestProcessor;
    private McpController controller;

    @BeforeEach
    void setUp() {
        requestProcessor = mock(McpTransportRequestProcessor.class);
        controller = new McpController(requestProcessor);
    }

    @Test
    void rejectsPostWithoutBothRequiredAcceptTypes() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/mcp").accept(MediaType.APPLICATION_JSON));

        StepVerifier.create(controller.handlePost("{}", null, exchange))
                .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .verifyComplete();

        verifyNoInteractions(requestProcessor);
    }

    @Test
    void mapsInitializeResultToJsonResponseWithSessionHeader() {
        when(requestProcessor.processPostRequest(eq("{}"), eq(null), any(McpTransportContext.class)))
                .thenReturn(Mono.just(new McpPostResult.InitializeSuccess("session-1", "{\"ok\":true}")));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/mcp")
                        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                        .header("X-API-Key", "test-key"));

        ResponseEntity<?> response = controller.handlePost("{}", null, exchange).block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(response.getHeaders().getFirst(HttpHeaders.MCP_SESSION_ID)).isEqualTo("session-1");
        assertThat(response.getBody()).isEqualTo("{\"ok\":true}");
    }

    @Test
    void mapsGetAndDeleteResults() {
        when(requestProcessor.processGetRequest(eq("session-1"), eq(null), any(McpTransportContext.class)))
                .thenReturn(Mono.just(new McpGetResult.SseStream(Flux.empty())));
        when(requestProcessor.processDeleteRequest(eq("session-1"), any(McpTransportContext.class)))
                .thenReturn(Mono.just(new McpDeleteResult.MethodNotAllowed()));

        MockServerWebExchange getExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/mcp").accept(MediaType.TEXT_EVENT_STREAM));
        ResponseEntity<?> getResponse = controller.handleGet("session-1", null, getExchange).block();

        MockServerWebExchange deleteExchange = MockServerWebExchange.from(
                MockServerHttpRequest.delete("/mcp"));
        ResponseEntity<Void> deleteResponse =
                controller.handleDelete("session-1", deleteExchange).block();

        assertThat(getResponse).isNotNull();
        assertThat(getResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getResponse.getHeaders().getContentType()).isEqualTo(MediaType.TEXT_EVENT_STREAM);
        assertThat(deleteResponse).isNotNull();
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }
}
