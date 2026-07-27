-- =====================================================================
-- V3: 将 Tool 与 ToolCollection 的关系从一对多改为多对多
-- ---------------------------------------------------------------------
-- 变更概要：
--   1. 创建中间表 mcp_tool_collection_mappings
--   2. 将 mcp_tools.collection_id 的存量数据迁移到中间表
--   3. 移除 mcp_tools.collection_id 字段及其外键、索引
--   4. 修正 mcp_client_tool_collections 外键为 ON DELETE CASCADE
-- =====================================================================

-- 1. 创建中间表 mcp_tool_collection_mappings（多对多关联表）
CREATE TABLE mcp_tool_collection_mappings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tool_id BIGINT NOT NULL,
    collection_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tcm_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id) ON DELETE CASCADE,
    CONSTRAINT fk_tcm_collection FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id) ON DELETE CASCADE,
    CONSTRAINT uk_tcm_tool_collection UNIQUE (tool_id, collection_id)
);
-- 为按集合查询工具列表的场景建立索引
CREATE INDEX idx_tcm_collection_id ON mcp_tool_collection_mappings(collection_id);

-- 2. 存量数据迁移：将原 mcp_tools.collection_id 迁移到中间表
INSERT INTO mcp_tool_collection_mappings (tool_id, collection_id)
SELECT id, collection_id FROM mcp_tools WHERE collection_id IS NOT NULL;

-- 3. 移除 mcp_tools.collection_id 字段（先删外键，再删索引，最后删列）
ALTER TABLE mcp_tools DROP FOREIGN KEY fk_tools_collection;
DROP INDEX idx_mcp_tools_collection_id ON mcp_tools;
ALTER TABLE mcp_tools DROP COLUMN collection_id;

-- 4. 修正 mcp_client_tool_collections 外键为 ON DELETE CASCADE
--    （原外键无级联删除，删除集合时需级联清理 client 授权关系）
ALTER TABLE mcp_client_tool_collections DROP FOREIGN KEY fk_ctc_collection;
ALTER TABLE mcp_client_tool_collections ADD CONSTRAINT fk_ctc_collection
    FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id) ON DELETE CASCADE;
