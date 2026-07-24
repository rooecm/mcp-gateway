package com.mcpgateway.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Getter
@Setter
@NoArgsConstructor
@Table("mcp_tools_mcp_native")
public class ToolMcpNative {

    @Id
    private Long id;

    private Long toolId;

    private String endpoint;

    private String transport;

    private String upstreamToolName;

    private String backendAuthType;

    private String backendAuthConfig;
}
