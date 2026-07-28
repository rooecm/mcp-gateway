package com.mcpgateway.management.dto;

/**
 * API Key 下拉选项 DTO，仅暴露可展示字段（不含敏感 hash）。
 */
public record ApiKeyOptionDto(Long id, String name, String keyPrefix) {
}
