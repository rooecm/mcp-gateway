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
@Table("tool_invocation_logs")
public class ToolInvocationLog {

    @Id
    private Long id;

    private Long apiKeyId;

    private Long clientId;

    private Long toolId;

    private String toolName;

    private String protocol;

    private String status;

    private String errorMessage;

    private Integer durationMs;

    private String requestIp;

    private LocalDateTime invokedAt;
}
