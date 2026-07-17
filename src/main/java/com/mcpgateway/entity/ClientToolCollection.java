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
@Table("mcp_client_tool_collections")
public class ClientToolCollection {

    @Id
    private Long id;

    private Long clientId;

    private Long collectionId;

    private LocalDateTime grantedAt;

    private String grantedBy;
}
