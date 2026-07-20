package com.mcpgateway.gateway.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Simplified MCP upstream client that calls a remote MCP Server via JSON-RPC
 * 2.0 over HTTP.
 * <p>
 * Instead of using the full MCP Client SDK, this client directly constructs a
 * {@code tools/call} JSON-RPC request, POSTs it to the upstream endpoint, and
 * extracts the text content from the response. This is sufficient for the MVP
 * gateway use-case.
 */
@Component
public class McpUpstreamClient {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    /**
     * Constructs the client from the shared {@link WebClient.Builder} bean.
     *
     * @param webClientBuilder the pre-configured WebClient builder
     * @param objectMapper     the Jackson ObjectMapper for JSON processing
     */
    public McpUpstreamClient(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    /**
     * Calls an upstream MCP tool via JSON-RPC.
     *
     * @param endpoint         the upstream MCP Server endpoint URL
     * @param transport        the transport type (unused in this simplified implementation,
     *                         kept for API completeness)
     * @param upstreamToolName the name of the tool on the upstream server
     * @param arguments        the tool arguments
     * @return a {@link Mono} emitting the text content from the upstream response
     */
    public Mono<String> callUpstreamTool(String endpoint, String transport,
                                          String upstreamToolName, Map<String, Object> arguments) {
        return callUpstreamTool(endpoint, transport, upstreamToolName, arguments, null);
    }

    /**
     * Calls an upstream MCP tool via JSON-RPC with optional headers.
     *
     * @param endpoint         the upstream MCP Server endpoint URL
     * @param transport        the transport type (unused in this simplified implementation)
     * @param upstreamToolName the name of the tool on the upstream server
     * @param arguments        the tool arguments
     * @param headers          optional request headers (e.g. for backend auth)
     * @return a {@link Mono} emitting the text content from the upstream response
     */
    public Mono<String> callUpstreamTool(String endpoint, String transport,
                                          String upstreamToolName, Map<String, Object> arguments,
                                          MultiValueMap<String, String> headers) {
        // Build JSON-RPC 2.0 request
        ObjectNode requestBody = objectMapper.createObjectNode();
        requestBody.put("jsonrpc", "2.0");
        requestBody.put("method", "tools/call");

        ObjectNode params = objectMapper.createObjectNode();
        params.put("name", upstreamToolName);
        params.set("arguments", objectMapper.valueToTree(arguments != null ? arguments : Map.of()));
        requestBody.set("params", params);

        requestBody.put("id", 1);

        WebClient.RequestHeadersSpec<?> spec = webClient.post()
                .uri(endpoint)
                .bodyValue(requestBody.toString());

        if (headers != null && !headers.isEmpty()) {
            spec = headers.entrySet().stream()
                    .reduce(spec,
                            (s, entry) -> s.header(entry.getKey(),
                                    entry.getValue().toArray(new String[0])),
                            (s1, s2) -> s1);
        }

        return spec.retrieve()
                .bodyToMono(String.class)
                .map(this::extractContent);
    }

    /**
     * Extracts the text content from a JSON-RPC response.
     * <p>
     * Expected response format:
     * <pre>{@code
     * {"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"..."}],"isError":false}}
     * }</pre>
     *
     * @param responseBody the raw JSON-RPC response
     * @return the concatenated text content
     */
    private String extractContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);

            // Check for JSON-RPC error
            JsonNode errorNode = root.path("error");
            if (!errorNode.isMissingNode()) {
                JsonNode messageNode = errorNode.path("message");
                return messageNode.isMissingNode() ? "Upstream error" : messageNode.asText();
            }

            // Extract result.content[].text
            JsonNode contentArray = root.path("result").path("content");
            if (contentArray.isArray() && !contentArray.isEmpty()) {
                JsonNode isErrorNode = root.path("result").path("isError");
                boolean isError = isErrorNode.asBoolean(false);

                StringBuilder sb = new StringBuilder();
                for (JsonNode item : contentArray) {
                    JsonNode textNode = item.path("text");
                    if (!textNode.isMissingNode()) {
                        sb.append(textNode.asText());
                    }
                }
                if (isError) {
                    return "Upstream tool error: " + sb;
                }
                return sb.toString();
            }

            // Fallback: return the entire result object
            JsonNode resultNode = root.path("result");
            if (!resultNode.isMissingNode()) {
                return resultNode.toString();
            }

            return responseBody;
        } catch (Exception e) {
            return responseBody;
        }
    }
}
