-- 1. clients
CREATE TABLE clients (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

-- 2. api_keys
CREATE TABLE api_keys (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id BIGINT NOT NULL,
    key_prefix VARCHAR(20) NOT NULL,
    key_hash VARCHAR(64) NOT NULL,
    key_salt VARCHAR(32) NOT NULL,
    name VARCHAR(100) NOT NULL,
    expires_at TIMESTAMP,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_api_keys_client FOREIGN KEY (client_id) REFERENCES clients(id),
    CONSTRAINT uk_api_keys_hash UNIQUE (key_hash)
);
CREATE INDEX idx_api_keys_client_id ON api_keys(client_id);

-- 3. mcp_tool_collections
CREATE TABLE mcp_tool_collections (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    namespace VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_collections_namespace UNIQUE (namespace)
);

-- 4. mcp_tools（基表）
CREATE TABLE mcp_tools (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    display_name VARCHAR(200),
    description TEXT NOT NULL,
    protocol VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    timeout_ms INT DEFAULT 10000,
    retry_count INT DEFAULT 2,
    circuit_breaker_enabled BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_tools_collection FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id),
    CONSTRAINT uk_tools_name UNIQUE (name)
);
CREATE INDEX idx_mcp_tools_collection_id ON mcp_tools(collection_id);
CREATE INDEX idx_mcp_tools_protocol_status ON mcp_tools(protocol, status);

-- 5. mcp_tools_http（1:1 扩展表）
CREATE TABLE mcp_tools_http (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tool_id BIGINT NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    backend_auth_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    backend_auth_config TEXT,
    CONSTRAINT fk_http_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id) ON DELETE CASCADE,
    CONSTRAINT uk_http_tool_id UNIQUE (tool_id)
);

-- 6. mcp_tools_mcp_native（1:1 扩展表）
CREATE TABLE mcp_tools_mcp_native (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tool_id BIGINT NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    transport VARCHAR(20) NOT NULL,
    upstream_tool_name VARCHAR(200) NOT NULL,
    backend_auth_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    backend_auth_config TEXT,
    CONSTRAINT fk_mcp_native_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id) ON DELETE CASCADE,
    CONSTRAINT uk_mcp_native_tool_id UNIQUE (tool_id)
);

-- 7. mcp_tool_param_mappings
CREATE TABLE mcp_tool_param_mappings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tool_id BIGINT NOT NULL,
    mcp_param_name VARCHAR(200) NOT NULL,
    backend_param_name VARCHAR(200) NOT NULL,
    param_type VARCHAR(50) NOT NULL,
    param_description TEXT,
    param_constraints TEXT,
    param_location VARCHAR(20),
    required BOOLEAN NOT NULL DEFAULT FALSE,
    default_value TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_param_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id) ON DELETE CASCADE,
    CONSTRAINT uk_param_tool_name UNIQUE (tool_id, mcp_param_name)
);
CREATE INDEX idx_param_mappings_tool_id ON mcp_tool_param_mappings(tool_id);

-- 8. mcp_tool_output_mappings
CREATE TABLE mcp_tool_output_mappings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tool_id BIGINT NOT NULL,
    mcp_output_name VARCHAR(200) NOT NULL,
    backend_output_name VARCHAR(200) NOT NULL,
    output_type VARCHAR(50),
    output_description TEXT,
    CONSTRAINT fk_output_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id) ON DELETE CASCADE,
    CONSTRAINT uk_output_tool_name UNIQUE (tool_id, mcp_output_name)
);

-- 9. mcp_client_tool_collections
CREATE TABLE mcp_client_tool_collections (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id BIGINT NOT NULL,
    collection_id BIGINT NOT NULL,
    granted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    granted_by VARCHAR(100),
    CONSTRAINT fk_ctc_client FOREIGN KEY (client_id) REFERENCES clients(id),
    CONSTRAINT fk_ctc_collection FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id),
    CONSTRAINT uk_ctc_client_collection UNIQUE (client_id, collection_id)
);
CREATE INDEX idx_client_tool_collections_client_id ON mcp_client_tool_collections(client_id);

-- 10. security_policies
CREATE TABLE security_policies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    api_key_id BIGINT,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(30) NOT NULL,
    config TEXT NOT NULL,
    priority INT NOT NULL DEFAULT 100,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_policies_api_key FOREIGN KEY (api_key_id) REFERENCES api_keys(id)
);

-- 11. tool_invocation_logs（审计表）
CREATE TABLE tool_invocation_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    api_key_id BIGINT,
    client_id BIGINT,
    tool_id BIGINT,
    tool_name VARCHAR(200) NOT NULL,
    protocol VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT,
    duration_ms INT,
    request_ip VARCHAR(45),
    invoked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_logs_api_key FOREIGN KEY (api_key_id) REFERENCES api_keys(id),
    CONSTRAINT fk_logs_client FOREIGN KEY (client_id) REFERENCES clients(id),
    CONSTRAINT fk_logs_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id)
);
CREATE INDEX idx_invocation_logs_apikey_invoked_at ON tool_invocation_logs(api_key_id, invoked_at);

-- 12. mcp_resources（预留表，未来扩展）
CREATE TABLE mcp_resources (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    uri VARCHAR(500) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    mime_type VARCHAR(100),
    source_type VARCHAR(20) NOT NULL,
    content TEXT,
    tool_id BIGINT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_resources_collection FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id),
    CONSTRAINT fk_resources_tool FOREIGN KEY (tool_id) REFERENCES mcp_tools(id) ON DELETE SET NULL,
    CONSTRAINT uk_resources_uri UNIQUE (uri)
);
CREATE INDEX idx_mcp_resources_collection_id ON mcp_resources(collection_id);

-- 13. mcp_resource_templates（预留表，可选扩展）
CREATE TABLE mcp_resource_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    uri_template VARCHAR(500) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    mime_type VARCHAR(100),
    parameters_schema TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_rtemplates_collection FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id),
    CONSTRAINT uk_rtemplates_uri UNIQUE (uri_template)
);
CREATE INDEX idx_resource_templates_collection_id ON mcp_resource_templates(collection_id);
