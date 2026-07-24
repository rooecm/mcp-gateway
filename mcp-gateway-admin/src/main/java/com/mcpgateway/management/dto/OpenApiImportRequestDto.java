package com.mcpgateway.management.dto;

public record OpenApiImportRequestDto(
    String specContent,  // OpenAPI JSON/YAML 内容
    String specUrl,      // 或 URL
    Long collectionId,    // 导入到哪个集合
    String namespace      // 命名空间
) {}
