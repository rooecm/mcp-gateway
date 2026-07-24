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
@Table("security_policies")
public class SecurityPolicyEntity {

    @Id
    private Long id;

    private Long apiKeyId;

    private String name;

    private String type;

    private String config;

    private Integer priority;

    private Boolean enabled;

    private LocalDateTime createdAt;
}
