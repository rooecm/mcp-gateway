-- 1. 测试客户端
INSERT INTO clients (name, description, status) VALUES ('Test Client', 'Development test client', 'ACTIVE');

-- 2. API Key
-- 明文 key: mg_dev_test_key_001
-- HMAC secret: default-hmac-secret-change-me
-- HMAC-SHA256(secret, key) = f3639034bbfcea4a7d473815d4616c990d9a1ea04462faec235aaeb721face8a
INSERT INTO api_keys (client_id, key_prefix, key_hash, key_salt, name, status)
VALUES (1, 'mg_dev_', 'f3639034bbfcea4a7d473815d4616c990d9a1ea04462faec235aaeb721face8a', 'dev-static-salt', 'Dev Test Key', 'ACTIVE');

-- 3. 工具集合
INSERT INTO mcp_tool_collections (name, description, namespace, status)
VALUES ('Echo Service', 'HTTP echo testing tools', 'echo', 'ACTIVE');

-- 4. HTTP 工具（基表）
INSERT INTO mcp_tools (collection_id, name, display_name, description, protocol, status, timeout_ms, retry_count, circuit_breaker_enabled)
VALUES (1, 'echo__httpbin_get', 'HTTPBin GET', 'Calls httpbin.codingide.com/get endpoint with query parameters. Useful for testing HTTP connectivity and parameter passing.', 'HTTP', 'ACTIVE', 10000, 2, FALSE);

-- 5. HTTP 扩展表
INSERT INTO mcp_tools_http (tool_id, endpoint, http_method, backend_auth_type, backend_auth_config)
VALUES (1, 'https://httpbin.codingide.com/get', 'GET', 'NONE', NULL);

-- 6. 参数映射
INSERT INTO mcp_tool_param_mappings (tool_id, mcp_param_name, backend_param_name, param_type, param_description, param_location, required)
VALUES
(1, 'queryParam', 'queryParam', 'string', 'Query parameter to echo back', 'query', FALSE),
(1, 'customHeader', 'X-Custom-Header', 'string', 'Custom header to send', 'header', FALSE);

-- 7. 授权映射
INSERT INTO mcp_client_tool_collections (client_id, collection_id, granted_by)
VALUES (1, 1, 'system');
