package com.mcpgateway.common.protocol;

/**
 * Startup-time tool registration carrier, replacing the SDK's
 * {@code List<AsyncToolSpecification>} bean.
 * <p>
 * Bundles a {@link ToolDefinition} with its {@link ToolCallHandler} so that
 * the adapter layer can convert them to SDK types in one place.
 *
 * @param definition the tool definition
 * @param handler    the call handler for this tool
 */
public record ToolRegistration(ToolDefinition definition, ToolCallHandler handler) {}
