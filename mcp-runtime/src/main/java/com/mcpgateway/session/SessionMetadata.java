package com.mcpgateway.session;

/**
 * Session 元数据，存储在 Redis 中用于跨节点监控。
 * <p>
 * Session 实例本身保持节点本地（SSE 流不可跨节点共享），但元数据
 * （sessionId + nodeId + 创建时间）在 Redis 中共享，使得任意节点
 * 都能查询当前活跃的 MCP Session 分布情况。
 *
 * @param sessionId MCP Streamable HTTP Session 的唯一标识
 * @param nodeId    创建该 Session 的集群节点 ID
 * @param createdAt Session 创建时间戳（epoch millis）
 */
public record SessionMetadata(
        String sessionId,
        String nodeId,
        long createdAt
) {}
