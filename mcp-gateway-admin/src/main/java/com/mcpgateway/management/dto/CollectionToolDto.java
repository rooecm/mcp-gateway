package com.mcpgateway.management.dto;

/**
 * 集合下关联工具的精简视图，供集合管理页弹框展示使用。
 */
public record CollectionToolDto(
        Long id,
        String name,
        String displayName,
        String description,
        String protocol,
        String status) {
}
