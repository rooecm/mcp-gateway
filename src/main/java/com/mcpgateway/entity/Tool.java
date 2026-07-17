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

    private Long collectionId;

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
