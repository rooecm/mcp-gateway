package com.mcpgateway.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * 工具与工具集合的多对多映射实体。
 *
 * <p>对应数据库表 {@code mcp_tool_collection_mappings}，记录单个 Tool 所属的
 * 一个或多个 ToolCollection 关系。取代了原先 {@code mcp_tools.collection_id}
 * 的一对多外键设计。
 *
 * @see com.mcpgateway.entity.Tool
 * @see com.mcpgateway.entity.ToolCollection
 */
@Getter
@Setter
@NoArgsConstructor
@Table("mcp_tool_collection_mappings")
public class ToolCollectionMapping {

    @Id
    private Long id;

    private Long toolId;

    private Long collectionId;

    private LocalDateTime createdAt;
}
