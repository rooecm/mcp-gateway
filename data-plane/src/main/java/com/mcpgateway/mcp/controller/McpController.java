package com.mcpgateway.mcp.controller;

import com.mcpgateway.cluster.RedisSharedTransportProvider;
import com.mcpgateway.cluster.RedisSharedTransportProvider.McpPostResult;
import com.mcpgateway.cluster.RedisSharedTransportProvider.McpGetResult;
import com.mcpgateway.cluster.RedisSharedTransportProvider.McpDeleteResult;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.HttpHeaders;
import io.modelcontextprotocol.spec.McpError;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST controller that serves as the HTTP entry point for MCP Streamable HTTP
 * protocol requests. Delegates all protocol logic to
 * {@link RedisSharedTransportProvider} and maps the sealed result types to
 * HTTP responses.
 * <p>
 * Endpoints:
 * <ul>
 *   <li>{@code POST /mcp} — process JSON-RPC messages (initialize / request / response / notification)</li>
 *   <li>{@code GET /mcp} — open an SSE listening stream for an existing session</li>
 *   <li>{@code DELETE /mcp} — delete a session</li>
 * </ul>
 * The endpoint path is configurable via
 * {@code mcp.gateway.cluster.transport.mcp-endpoint} (default {@code /mcp}).
 */
@RestController
@RequestMapping("${mcp.gateway.cluster.transport.mcp-endpoint:/mcp}")
public class McpController {

    private final RedisSharedTransportProvider provider;

    public McpController(RedisSharedTransportProvider provider) {
        this.provider = provider;
    }

    // ------------------------------------------------------------------
    //  POST /mcp — process JSON-RPC messages
    // ------------------------------------------------------------------

    /**
     * Handles POST requests containing JSON-RPC messages. Supports initialize,
     * request, response, and notification message types.
     * <p>
     * The Accept header must include both {@code application/json} and
     * {@code text/event-stream}.
     *
     * @param body        the raw JSON-RPC request body
     * @param sessionId   the session ID from the MCP-Session-Id header (may be null)
     * @param exchange    the current server web exchange
     * @return a {@link ResponseEntity} wrapping the protocol result
     */
    @PostMapping(produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_EVENT_STREAM_VALUE})
    public Mono<ResponseEntity<?>> handlePost(
            @RequestBody(required = false) String body,
            @RequestHeader(value = HttpHeaders.MCP_SESSION_ID, required = false) String sessionId,
            ServerWebExchange exchange) {

        // Validate Accept header — must include both JSON and SSE
        List<MediaType> acceptHeaders = exchange.getRequest().getHeaders().getAccept();
        if (!(acceptHeaders.contains(MediaType.APPLICATION_JSON)
                && acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM))) {
            return Mono.just(ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new McpError("Accept header must include both application/json and text/event-stream")));
        }

        // Empty request body
        if (body == null || body.isBlank()) {
            return Mono.just(ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new McpError("Empty request body")));
        }

        McpTransportContext transportContext = extractTransportContext(exchange);

        return provider.processPostRequest(body, sessionId, transportContext)
                .map(this::toPostResponseEntity);
    }

    // ------------------------------------------------------------------
    //  GET /mcp — open SSE listening stream
    // ------------------------------------------------------------------

    /**
     * Handles GET requests to open a listening SSE stream for an existing
     * session. Optionally replays missed events if the Last-Event-ID header
     * is present.
     *
     * @param sessionId   the session ID from the MCP-Session-Id header
     * @param lastEventId the Last-Event-ID header value (may be null)
     * @param exchange    the current server web exchange
     * @return a {@link ResponseEntity} wrapping the protocol result
     */
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Mono<ResponseEntity<?>> handleGet(
            @RequestHeader(value = HttpHeaders.MCP_SESSION_ID, required = false) String sessionId,
            @RequestHeader(value = HttpHeaders.LAST_EVENT_ID, required = false) String lastEventId,
            ServerWebExchange exchange) {

        if (sessionId == null || sessionId.isBlank()) {
            return Mono.just(ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new McpError("MCP-Session-Id header is required")));
        }

        // Validate Accept header
        List<MediaType> acceptHeaders = exchange.getRequest().getHeaders().getAccept();
        if (!acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM)) {
            return Mono.just(ResponseEntity.badRequest().build());
        }

        McpTransportContext transportContext = extractTransportContext(exchange);

        return provider.processGetRequest(sessionId, lastEventId, transportContext)
                .map(this::toGetResponseEntity);
    }

    // ------------------------------------------------------------------
    //  DELETE /mcp — delete session
    // ------------------------------------------------------------------

    /**
     * Handles DELETE requests to remove a session.
     *
     * @param sessionId the session ID from the MCP-Session-Id header
     * @param exchange  the current server web exchange
     * @return a {@link ResponseEntity} indicating the outcome
     */
    @DeleteMapping
    public Mono<ResponseEntity<Void>> handleDelete(
            @RequestHeader(value = HttpHeaders.MCP_SESSION_ID, required = false) String sessionId,
            ServerWebExchange exchange) {

        if (sessionId == null || sessionId.isBlank()) {
            return Mono.just(ResponseEntity.badRequest().build());
        }

        McpTransportContext transportContext = extractTransportContext(exchange);

        return provider.processDeleteRequest(sessionId, transportContext)
                .map(this::toDeleteResponseEntity);
    }

    // ------------------------------------------------------------------
    //  Result mapping methods
    // ------------------------------------------------------------------

    /**
     * Maps a {@link McpPostResult} to a {@link ResponseEntity}.
     */
    private ResponseEntity<?> toPostResponseEntity(McpPostResult result) {
        return switch (result) {
            case McpPostResult.InitializeSuccess init -> ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.MCP_SESSION_ID, init.sessionId())
                    .body(init.jsonBody());
            case McpPostResult.Accepted acc -> ResponseEntity.accepted().build();
            case McpPostResult.SseStream sse -> ResponseEntity.ok()
                    .contentType(MediaType.TEXT_EVENT_STREAM)
                    .body(sse.stream());
            case McpPostResult.Error err -> ResponseEntity.status(err.status())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new McpError(err.message()));
        };
    }

    /**
     * Maps a {@link McpGetResult} to a {@link ResponseEntity}.
     */
    private ResponseEntity<?> toGetResponseEntity(McpGetResult result) {
        return switch (result) {
            case McpGetResult.SseStream sse -> ResponseEntity.ok()
                    .contentType(MediaType.TEXT_EVENT_STREAM)
                    .body(sse.stream());
            case McpGetResult.NotFound notFound -> ResponseEntity.notFound().build();
            case McpGetResult.Error err -> ResponseEntity.status(err.status())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new McpError(err.message()));
        };
    }

    /**
     * Maps a {@link McpDeleteResult} to a {@link ResponseEntity}.
     */
    private ResponseEntity<Void> toDeleteResponseEntity(McpDeleteResult result) {
        return switch (result) {
            case McpDeleteResult.Ok ok -> ResponseEntity.ok().build();
            case McpDeleteResult.NotFound notFound -> ResponseEntity.notFound().build();
            case McpDeleteResult.MethodNotAllowed notAllowed -> ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
            case McpDeleteResult.Error err -> ResponseEntity.status(err.status()).build();
        };
    }

    // ------------------------------------------------------------------
    //  Transport context extraction
    // ------------------------------------------------------------------

    /**
     * Extracts the transport context from the HTTP request. Currently
     * propagates the {@code X-API-Key} header so that tool handlers can
     * access it via {@code exchange.transportContext().get("apiKey")}.
     *
     * @param exchange the current server web exchange
     * @return the transport context for the request
     */
    private McpTransportContext extractTransportContext(ServerWebExchange exchange) {
        String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");
        Map<String, Object> contextMap = new HashMap<>();
        if (apiKey != null && !apiKey.isBlank()) {
            contextMap.put("apiKey", apiKey);
        }
        return McpTransportContext.create(contextMap);
    }
}
