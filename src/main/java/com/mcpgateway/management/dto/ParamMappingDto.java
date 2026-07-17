package com.mcpgateway.management.dto;

public record ParamMappingDto(
    String mcpParamName,
    String backendParamName,
    String paramType,
    String paramDescription,
    String paramConstraints,  // JSON
    String paramLocation,  // path/query/header/body
    Boolean required,
    String defaultValue
) {}
