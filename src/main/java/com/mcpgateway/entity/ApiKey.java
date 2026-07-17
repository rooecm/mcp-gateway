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
@Table("api_keys")
public class ApiKey {

    @Id
    private Long id;

    private Long clientId;

    private String keyPrefix;

    private String keyHash;

    private String keySalt;

    private String name;

    private LocalDateTime expiresAt;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
