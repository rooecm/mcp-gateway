package com.mcpgateway.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Table("mcp_tool_param_mappings")
public class ToolParamMapping {

    @Id
    private Long id;

    private Long toolId;

    private String mcpParamName;

    private String backendParamName;

    private String paramType;

    private String paramDescription;

    private String paramConstraints;

    private String paramLocation;

    private Boolean required;

    private String defaultValue;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
