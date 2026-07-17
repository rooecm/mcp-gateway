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
@Table("mcp_tool_collections")
public class ToolCollection {

    @Id
    private Long id;

    private String name;

    private String description;

    private String namespace;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
