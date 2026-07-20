package com.mcpgateway.cluster;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 集群节点唯一标识，在应用启动时生成。
 * <p>
 * 用于区分自己发布的 Redis 消息和其他节点的消息：
 * 当节点收到自己发布的消息时，会直接忽略，避免重复执行。
 */
@Component
public class ClusterNodeId {

    private static final Logger log = LoggerFactory.getLogger(ClusterNodeId.class);

    private final String nodeId = UUID.randomUUID().toString();

    /**
     * 返回当前节点的唯一标识。
     *
     * @return 节点 ID（UUID 字符串）
     */
    public String getNodeId() {
        return nodeId;
    }
}
