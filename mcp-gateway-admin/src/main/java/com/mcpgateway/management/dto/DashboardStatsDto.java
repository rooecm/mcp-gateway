package com.mcpgateway.management.dto;

/**
 * 仪表盘统计数据：各核心资源的数量汇总。
 */
public record DashboardStatsDto(long toolCount, long collectionCount, long apiKeyCount, long clientCount) {
}
