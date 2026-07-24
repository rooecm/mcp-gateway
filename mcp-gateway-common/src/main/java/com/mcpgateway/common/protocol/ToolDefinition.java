package com.mcpgateway.common.protocol;

/**
 * Domain-level tool definition, decoupled from the MCP SDK.
 * <p>
 * Carries the tool name, description, and JSON Schema (as a string) that
 * describe the tool's input parameters. This is the business-facing
 * representation used by the registration port; conversion to SDK types
 * happens exclusively in the adapter layer.
 *
 * @param name            the tool name
 * @param description     the tool description
 * @param inputSchemaJson the JSON Schema string describing input parameters
 */
public record ToolDefinition(String name, String description, String inputSchemaJson) {}
