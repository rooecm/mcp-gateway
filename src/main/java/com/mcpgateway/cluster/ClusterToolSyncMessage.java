package com.mcpgateway.cluster;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data Transfer Object for cross-node tool synchronisation messages.
 * <p>
 * Serialized to JSON and transmitted via Redis Pub/Sub on the channel
 * {@link #CHANNEL}. Each message carries the sender's {@code nodeId} so that
 * the receiving node can skip messages it originated, preventing loops.
 *
 * @param nodeId       the unique identifier of the publishing node
 * @param action       one of {@link #ACTION_REGISTER}, {@link #ACTION_UNREGISTER},
 *                     {@link #ACTION_REREGISTER}
 * @param toolId       the database ID of the tool (used by REGISTER and REREGISTER)
 * @param toolName     the tool name (used by UNREGISTER)
 * @param oldToolName  the previous tool name (used by REREGISTER)
 */
public record ClusterToolSyncMessage(
        @JsonProperty("nodeId") String nodeId,
        @JsonProperty("action") String action,
        @JsonProperty("toolId") Long toolId,
        @JsonProperty("toolName") String toolName,
        @JsonProperty("oldToolName") String oldToolName
) {
    /** Redis channel name for cluster tool sync messages. */
    public static final String CHANNEL = "mcp:cluster:tool-sync";

    public static final String ACTION_REGISTER = "REGISTER";
    public static final String ACTION_UNREGISTER = "UNREGISTER";
    public static final String ACTION_REREGISTER = "REREGISTER";
}
