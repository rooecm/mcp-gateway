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
@Table("mcp_tools")
public class Tool {

    @Id
    private Long id;

    /**
     * 运行时缓存字段，记录该工具所属的全部集合 ID。
     *
     * <p>该字段不持久化到数据库，多对多关系由中间表
     * {@code mcp_tool_collection_mappings} 维护，由业务层在装配 Tool 时填充。
     */
    @org.springframework.data.annotation.Transient
    private java.util.Set<Long> collectionIds;

    private String name;

    private String displayName;

    private String description;

    private String protocol;

    private String status;

    private Integer timeoutMs;

    private Integer retryCount;

    private Boolean circuitBreakerEnabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
