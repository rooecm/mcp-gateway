package com.mcpgateway.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Getter
@Setter
@NoArgsConstructor
@Table("mcp_tool_output_mappings")
public class ToolOutputMapping {

    @Id
    private Long id;

    private Long toolId;

    private String mcpOutputName;

    private String backendOutputName;

    private String outputType;

    private String outputDescription;
}
