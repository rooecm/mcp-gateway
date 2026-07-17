# MCP Gateway 系统实现方案

## Context

需要构建一个 MCP Gateway 系统，使用 Spring Boot 框架，核心目标是：
1. 将现有外部系统的接口（HTTP REST / MCP 原生服务）封装为 MCP Server 工具服务，支持 OpenAPI 规范导入自动生成工具
2. 基于 API Key 的完整身份认证体系，设计为可扩展的安全策略框架（未来可扩展 JWT/HMAC）
3. 使用关系型数据库（MySQL/PostgreSQL）+ R2DBC 管理 API 密钥、工具集合、安全策略
4. 提供 Web 管理控制台，可视化管理密钥、工具集合、策略

**核心设计理念**：以 `mcp_tools` 基表 + 工具集合为数据模型核心。基表统一存储所有工具的公共属性（名称、描述、协议类型、超时、重试、熔断配置等），协议特有字段存储在 1:1 扩展表中。工具集合是逻辑分组和授权单元，客户端按工具集合级别授权访问。

**技术选型**：Spring Boot 3.5.x + Spring AI 1.1.x（MCP Server Boot Starter - WebFlux）+ Java 21 + Spring Security 6（Reactive）+ Spring Data R2DBC + Thymeleaf 管理界面。全链路响应式架构。

**仅支持两种协议**：
- **HTTP** — 将外部 REST API 封装为 MCP 工具
- **MCP_NATIVE** — 转发上游 MCP Server 的原生工具

**MCP 能力规划**：
- **Tools**（已实现）— 核心能力，将外部接口封装为可调用的 MCP 工具
- **Resources**（已设计，未来扩展）— 暴露可读取的数据源，如 API 文档、Schema、配置等，供 LLM 获取上下文
- **Prompts / Completions**（暂不启用）— 预定义模板和输入补全，当前场景价值有限

## 架构总览

```
[AI Client (Claude/GPT)]
      │  Streamable HTTP + X-API-Key
      ▼
┌───────────────────────────────────────────────────────────────┐
│            MCP Gateway (Spring Boot WebFlux)                  │
│                                                                │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │  Spring Security (Reactive)                              │  │
│  │  WebFilter: ApiKeyAuthWebFilter                          │  │
│  │  → HMAC-SHA256 验证 Key（Caffeine 缓存鉴权结果）          │  │
│  │  → 查 mcp_client_tool_collections 获取授权集合             │  │
│  │  → 写入 Reactor Context（ReactiveSecurityContextHolder）  │  │
│  │  + ReactiveSecurityPolicyEvaluator（Redis 限流）          │  │
│  └──────────┬───────────────────────────────────────────────┘  │
│             ▼                                                  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │  MCP Server (Spring AI MCP - WebFlux)                    │  │
│  │  Streamable HTTP Transport                              │  │
│  │  DatabaseToolCallbackProvider (ToolCallbackProvider)     │  │
│  │  McpAsyncServer.addTool / removeTool（动态注册）          │  │
│  └──────────┬───────────────────────────────────────────────┘  │
│             ▼                                                  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │  Tool Callback (per tool)                                │  │
│  │  call() → 读 Reactor Context 安全上下文                    │  │
│  │         → 校验 collection_id 授权                         │  │
│  │         → ToolDefinitionBuilder 构建 inputSchema          │  │
│  │         → 分发到 ToolHandler                             │  │
│  └──────────┬───────────────────────────────────────────────┘  │
│             ▼                                                  │
│  ┌─────────────────────┬──────────────────────────────────┐   │
│  │  HttpToolHandler    │  McpNativeToolHandler            │   │
│  │  (WebClient +       │  (MCP Client SDK +               │   │
│  │   Resilience4j)     │   Resilience4j)                  │   │
│  └────────┬────────────┴────────────┬─────────────────────┘   │
│           │                         │                          │
│  ┌────────┴─────────────────────────┴─────────────────────┐   │
│  │  DatabaseResourceProvider（未来扩展）                   │   │
│  │  resources/list → 从 mcp_resources 表加载               │   │
│  │  resources/read → 按 URI 读取资源内容                   │   │
│  └────────┬─────────────────────────┬─────────────────────┘   │
│           │                         │                          │
│  ┌────────┴─────────────────────────┴─────────────────────┐   │
│  │  Caffeine 缓存层 + R2DBC 数据层 + Management API        │   │
│  │  + Actuator/Micrometer + OpenTelemetry 链路追踪         │   │
│  │  + Web Console (Thymeleaf)                              │   │
│  └────────────────────────────────────────────────────────┘   │
└───────────────────────────────────────────────────────────────┘
      │                    │
      ▼                    ▼
[外部 REST API]       [上游 MCP Server]
```

## 数据库表设计（11 张核心表 + 2 张预留表）

### 表关系总览

```
clients (1) ──< (N) api_keys ──< (N) security_policies
   │
   │ (M:N)
   ▼
mcp_client_tool_collections ──> mcp_tool_collections (1) ──< (N) mcp_tools (基表)
                                                               │
                                              ┌────────────────┼────────────────┐
                                              │ (1:1)          │ (1:1)           │ (1:N)
                                              ▼                ▼                 ▼
                                    mcp_tools_http    mcp_tools_mcp_native   mcp_tool_param_mappings
                                                              │
                                                              │ (1:N, 可选)
                                                              ▼
                                                    mcp_tool_output_mappings

mcp_tool_collections (1) ──< (N) mcp_resources (未来扩展)
                                  │
                                  │ (1:N, 可选)
                                  ▼
                          mcp_resource_templates (可选, 未来扩展)

api_keys (1) ──< (N) tool_invocation_logs ──> mcp_tools (基表)
clients (1) ──< (N) tool_invocation_logs
```

**设计要点**：`mcp_tools` 是核心基表，统一存储所有工具的公共属性（名称、描述、协议、状态、超时、重试、熔断配置）。协议特有字段存储在 1:1 扩展表（`mcp_tools_http` / `mcp_tools_mcp_native`）中。输入/输出参数映射通过 `tool_id` 外键直接关联基表。删除基表记录时，扩展表和映射表通过 `ON DELETE CASCADE` 自动级联删除。`mcp_resources` 表为 Resources 能力预留，结构与 `mcp_tools` 对称，未来实现时通过 `DatabaseResourceProvider` 加载并注册为 MCP `ResourceSpecification` Bean。

### 1. `clients` — 客户端应用

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `name` | VARCHAR(100) | NOT NULL | 客户端名称 |
| `description` | VARCHAR(500) | | 描述 |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | ACTIVE / DISABLED |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |

### 2. `api_keys` — API 密钥

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `client_id` | BIGINT | FK → clients.id, NOT NULL | 所属客户端 |
| `key_prefix` | VARCHAR(20) | NOT NULL | 密钥前缀（展示用） |
| `key_hash` | VARCHAR(64) | NOT NULL, UNIQUE | HMAC-SHA256 哈希值（确定性，可按此字段直接查询） |
| `key_salt` | VARCHAR(32) | NOT NULL | 随机 salt（未来迁移到 PBKDF2 时预留） |
| `name` | VARCHAR(100) | NOT NULL | 密钥名称/标签 |
| `expires_at` | TIMESTAMP | | 过期时间（NULL=永不过期） |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | ACTIVE / REVOKED / EXPIRED |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |

> **哈希算法**：从纯 `SHA-256(raw_key)` 升级为 `HMAC-SHA256(server_secret, raw_key)`。`server_secret` 从环境变量 `GATEWAY_HMAC_SECRET` 读取。HMAC 是确定性函数，仍可按 `key_hash` 直接查询。`key_salt` 字段存储随机 salt，为未来迁移到 PBKDF2 预留。

### 3. `mcp_tool_collections` — 工具集合（授权单元 + 命名空间）

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `name` | VARCHAR(100) | NOT NULL | 集合名称（如 "订单服务"） |
| `description` | VARCHAR(500) | | 集合描述 |
| `namespace` | VARCHAR(50) | NOT NULL, UNIQUE | 命名空间前缀（如 `order__`），工具名自动加前缀 |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | ACTIVE / DISABLED |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |

### 4. `mcp_tools` — 工具基表（核心）

统一存储所有协议工具的公共属性。每条记录代表一个 MCP 工具，通过 `protocol` 字段区分具体协议，协议特有字段存储在 1:1 扩展表中。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `collection_id` | BIGINT | FK → mcp_tool_collections.id, NOT NULL | 所属工具集合 |
| `name` | VARCHAR(200) | NOT NULL, UNIQUE | 工具名称（含命名空间，如 `order__create`） |
| `display_name` | VARCHAR(200) | | 显示名称 |
| `description` | TEXT | NOT NULL | 工具描述（供 LLM 理解选择） |
| `protocol` | VARCHAR(20) | NOT NULL | 协议类型：HTTP / MCP_NATIVE |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | ACTIVE / DISABLED |
| `timeout_ms` | INT | DEFAULT 10000 | 下游调用超时（毫秒） |
| `retry_count` | INT | DEFAULT 2 | 重试次数（仅对网络错误重试） |
| `circuit_breaker_enabled` | BOOLEAN | DEFAULT FALSE | 是否启用熔断器 |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |

**索引**：
- `UNIQUE INDEX idx_mcp_tools_name` ON (`name`)
- `INDEX idx_mcp_tools_collection_id` ON (`collection_id`)
- `COMPOSITE INDEX idx_mcp_tools_protocol_status` ON (`protocol`, `status`)

### 5. `mcp_tools_http` — HTTP 协议扩展表（1:1）

存储 HTTP 协议特有的字段，与 `mcp_tools` 基表 1:1 关联。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `tool_id` | BIGINT | FK → mcp_tools.id, NOT NULL, UNIQUE | 关联基表（1:1） |
| `endpoint` | VARCHAR(500) | NOT NULL | 完整 URL（含路径模板，如 `https://api.example.com/v1/orders/{orderId}`） |
| `http_method` | VARCHAR(10) | NOT NULL | HTTP 方法：GET / POST / PUT / DELETE / PATCH |
| `backend_auth_type` | VARCHAR(20) | NOT NULL, DEFAULT 'NONE' | 后端认证类型：NONE / BEARER / BASIC / API_KEY |
| `backend_auth_config` | TEXT | | 后端认证凭证 JSON（AES-256 加密存储，非明文） |

> `backend_auth_config` 存储的是 AES-256 加密后的 JSON。加密密钥从环境变量 `GATEWAY_ENCRYPTION_KEY` 读取。服务层在写入时加密、读取时解密，对上层透明。

### 6. `mcp_tools_mcp_native` — MCP 原生协议扩展表（1:1）

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `tool_id` | BIGINT | FK → mcp_tools.id, NOT NULL, UNIQUE | 关联基表（1:1） |
| `endpoint` | VARCHAR(500) | NOT NULL | 上游 MCP Server 地址 |
| `transport` | VARCHAR(20) | NOT NULL | 传输方式：STREAMABLE / SSE |
| `upstream_tool_name` | VARCHAR(200) | NOT NULL | 上游 MCP Server 的原始工具名 |
| `backend_auth_type` | VARCHAR(20) | NOT NULL, DEFAULT 'NONE' | 后端认证类型：NONE / BEARER / BASIC / API_KEY |
| `backend_auth_config` | TEXT | | 后端认证凭证 JSON（AES-256 加密存储） |

### 7. `mcp_tool_param_mappings` — MCP 输入参数映射表

存储每个 MCP 工具的输入参数定义。通过 `tool_id` 直接外键关联 `mcp_tools` 基表。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `tool_id` | BIGINT | FK → mcp_tools.id, NOT NULL, ON DELETE CASCADE | 关联基表 |
| `mcp_param_name` | VARCHAR(200) | NOT NULL | MCP 输入参数名（构建 JSON Schema 的 property 名） |
| `backend_param_name` | VARCHAR(200) | NOT NULL | 后端协议实际参数名 |
| `param_type` | VARCHAR(50) | NOT NULL | JSON Schema 类型：string / number / integer / boolean / array / object |
| `param_description` | TEXT | | 参数描述（供 AI 理解参数用途） |
| `param_constraints` | TEXT | | 额外约束 JSON：`{"minLength":1,"maxLength":100,"pattern":"^[A-Z]","enum":["A","B"]}` |
| `param_location` | VARCHAR(20) | | HTTP 参数位置：path / query / header / body（仅 HTTP 有意义，MCP_NATIVE 为 NULL） |
| `required` | BOOLEAN | NOT NULL, DEFAULT FALSE | 是否必填 |
| `default_value` | TEXT | | 默认值（当 MCP 未传该参数时使用） |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |
| | | UNIQUE(tool_id, mcp_param_name) | 防重复映射 |

**索引**：`INDEX idx_param_mappings_tool_id` ON (`tool_id`)

**映射示例**（HTTP 工具 `order__create`，tool_id=1）：

| mcp_param_name | backend_param_name | param_type | param_location | required |
|----------------|-------------------|------------|----------------|----------|
| `orderId` | `orderId` | string | path | true |
| `customer` | `customer_name` | string | body | true |
| `amount` | `order_amount` | number | body | true |
| `page` | `page_num` | integer | query | false |
| `requestId` | `X-Request-ID` | string | header | false |

**inputSchema 构建流程**：查询 `tool_id` 的所有映射记录 → 每行生成一个 JSON Schema property（name=mcp_param_name, type=param_type, description=param_description, 合并 param_constraints）→ required 数组收集 required=true 的参数名 → 组装为完整 JSON Schema。

**执行流程**：AI 按 inputSchema 传参 → 查映射表将 mcp_param_name 转为 backend_param_name → 按 param_location 分发到 path/query/header/body。

### 8. `mcp_tool_output_mappings` — MCP 输出参数映射表（可选）

将后端返回值中的字段名映射到 MCP 输出字段名。可选表——当某工具无映射记录时，直接透传后端返回值。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `tool_id` | BIGINT | FK → mcp_tools.id, NOT NULL, ON DELETE CASCADE | 关联基表 |
| `mcp_output_name` | VARCHAR(200) | NOT NULL | MCP 输出字段名 |
| `backend_output_name` | VARCHAR(200) | NOT NULL | 后端返回值中的字段名 |
| `output_type` | VARCHAR(50) | | 字段类型：string / number / integer / boolean / array / object |
| `output_description` | TEXT | | 字段描述 |
| | | UNIQUE(tool_id, mcp_output_name) | 防重复映射 |

**行为规则**：
- 无映射记录 → 透传后端返回值（raw passthrough）
- 有映射记录 → 仅提取映射的字段，重命名为 mcp_output_name

### 9. `mcp_client_tool_collections` — 客户端-工具集合授权（M:N）

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `client_id` | BIGINT | FK → clients.id, NOT NULL | 客户端 |
| `collection_id` | BIGINT | FK → mcp_tool_collections.id, NOT NULL | 工具集合 |
| `granted_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | 授权时间 |
| `granted_by` | VARCHAR(100) | | 授权操作人 |
| | | UNIQUE(client_id, collection_id) | 防重复授权 |

**索引**：`INDEX idx_client_tool_collections_client_id` ON (`client_id`)

**授权逻辑**：客户端通过此表授权访问工具集合。API Key 鉴权时，查找 Key 所属 Client 被授权的所有 Collection，仅允许调用这些 Collection 下的 Tools。

### 10. `security_policies` — 安全策略

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `api_key_id` | BIGINT | FK → api_keys.id | 关联密钥（NULL=全局策略） |
| `name` | VARCHAR(100) | NOT NULL | 策略名称 |
| `type` | VARCHAR(30) | NOT NULL | RATE_LIMIT / IP_WHITELIST / TOOL_ACCESS / TIME_WINDOW |
| `config` | TEXT | NOT NULL | 策略配置 JSON（如 `{"maxRequests":100,"windowSeconds":60}`） |
| `priority` | INT | NOT NULL, DEFAULT 100 | 执行优先级（越小越先） |
| `enabled` | BOOLEAN | NOT NULL, DEFAULT TRUE | 是否启用 |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |

### 11. `tool_invocation_logs` — 工具调用审计表（新增）

记录每次工具调用的审计日志，用于可观测性和问题排查。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `api_key_id` | BIGINT | FK → api_keys.id | 调用使用的 API Key |
| `client_id` | BIGINT | FK → clients.id | 调用客户端 |
| `tool_id` | BIGINT | FK → mcp_tools.id | 被调用的工具 |
| `tool_name` | VARCHAR(200) | NOT NULL | 工具名称（冗余存储，便于历史查询） |
| `protocol` | VARCHAR(20) | NOT NULL | 协议类型：HTTP / MCP_NATIVE |
| `status` | VARCHAR(20) | NOT NULL | 调用结果：SUCCESS / FAILED |
| `error_message` | TEXT | | 失败时的错误信息 |
| `duration_ms` | INT | | 调用耗时（毫秒） |
| `request_ip` | VARCHAR(45) | | 请求来源 IP |
| `invoked_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | 调用时间 |

**索引**：`COMPOSITE INDEX idx_invocation_logs_apikey_invoked_at` ON (`api_key_id`, `invoked_at`)

### 12. `mcp_resources` — MCP 资源表（预留，未来扩展）

存储 MCP Resources 的元数据。结构与 `mcp_tools` 基表对称，通过 `collection_id` 关联到工具集合，复用授权体系。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `collection_id` | BIGINT | FK → mcp_tool_collections.id, NOT NULL | 所属工具集合（复用授权体系） |
| `uri` | VARCHAR(500) | NOT NULL, UNIQUE | 资源 URI（如 `gateway://order-api/openapi.json`） |
| `name` | VARCHAR(200) | NOT NULL | 资源名称 |
| `description` | TEXT | | 资源描述（供 LLM 理解资源用途） |
| `mime_type` | VARCHAR(100) | | 资源 MIME 类型（如 `application/json`、`text/plain`） |
| `source_type` | VARCHAR(20) | NOT NULL | 资源来源：STATIC（静态内容）/ DYNAMIC（动态生成）/ TOOL_LINKED（关联工具的文档） |
| `content` | TEXT | | 静态资源内容（source_type=STATIC 时使用） |
| `tool_id` | BIGINT | FK → mcp_tools.id, ON DELETE SET NULL | 关联工具（source_type=TOOL_LINKED 时，资源内容从工具的 OpenAPI 规范动态生成） |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | ACTIVE / DISABLED |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |

**索引**：
- `UNIQUE INDEX idx_mcp_resources_uri` ON (`uri`)
- `INDEX idx_mcp_resources_collection_id` ON (`collection_id`)

**设计要点**：
- 复用 `mcp_tool_collections` 的授权体系：客户端只能读取已授权集合下的 Resources
- `source_type=STATIC`：直接从 `content` 字段读取资源内容（如手动配置的 API 文档）
- `source_type=DYNAMIC`：由 `ResourceContentProvider` 动态生成内容（如实时查询后端 API 状态）
- `source_type=TOOL_LINKED`：从关联工具的 OpenAPI 规范自动生成资源内容（如导入时保存的规范原文）
- 未来实现时，通过 `DatabaseResourceProvider` 加载所有 ACTIVE 资源，注册为 Spring AI 的 `List<AsyncResourceSpecification>` Bean

### 13. `mcp_resource_templates` — MCP 资源模板表（预留，可选）

存储 URI 模板，支持参数化的动态资源（如 `gateway://logs/{date}`）。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, AUTO_INCREMENT | 主键 |
| `collection_id` | BIGINT | FK → mcp_tool_collections.id, NOT NULL | 所属工具集合 |
| `uri_template` | VARCHAR(500) | NOT NULL, UNIQUE | URI 模板（如 `gateway://order-api/logs/{date}`） |
| `name` | VARCHAR(200) | NOT NULL | 模板名称 |
| `description` | TEXT | | 模板描述 |
| `mime_type` | VARCHAR(100) | | 资源 MIME 类型 |
| `parameters_schema` | TEXT | | 模板参数的 JSON Schema（描述 {date} 等变量的类型和约束） |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | ACTIVE / DISABLED |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT NOW() | |
| `updated_at` | TIMESTAMP | | |

**索引**：
- `UNIQUE INDEX idx_resource_templates_uri` ON (`uri_template`)
- `INDEX idx_resource_templates_collection_id` ON (`collection_id`)

> **实现优先级**：`mcp_resource_templates` 为可选扩展，在 Resources 能力的第二阶段实现。第一阶段仅实现 `mcp_resources` 静态/动态资源。

### DDL 迁移脚本（V1__init_schema.sql）

```sql
-- 1. clients
CREATE TABLE clients (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    granted_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    invoked_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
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
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP,
    CONSTRAINT fk_rtemplates_collection FOREIGN KEY (collection_id) REFERENCES mcp_tool_collections(id),
    CONSTRAINT uk_rtemplates_uri UNIQUE (uri_template)
);
CREATE INDEX idx_resource_templates_collection_id ON mcp_resource_templates(collection_id);
```

## 项目结构

```
mcp-gateway/
├── pom.xml
├── src/main/java/com/mcpgateway/
│   ├── McpGatewayApplication.java
│   ├── config/
│   │   ├── McpServerConfig.java              # MCP Server 配置（对齐 Spring AI API）
│   │   ├── SecurityConfig.java               # Reactive Spring Security + CSRF 防护
│   │   ├── WebClientConfig.java              # 后端 HTTP 客户端
│   │   ├── R2dbcConfig.java                  # R2DBC 配置
│   │   ├── CacheConfig.java                  # Caffeine 缓存配置（鉴权缓存）
│   │   ├── ResilienceConfig.java              # Resilience4j 容错配置
│   │   └── ActuatorConfig.java               # Actuator + Micrometer 指标配置
│   ├── security/                             # 安全层（全响应式）
│   │   ├── filter/
│   │   │   └── ApiKeyAuthWebFilter.java      # API Key 认证过滤器
│   │   ├── manager/
│   │   │   └── ApiKeyReactiveAuthenticationManager.java
│   │   ├── context/
│   │   │   ├── ApiKeySecurityContext.java     # 安全上下文（含授权 Collection ID 集合）
│   │   │   └── ApiKeyServerSecurityContextRepository.java
│   │   └── policy/                           # 可扩展安全策略框架
│   │       ├── SecurityPolicy.java            # 策略接口（返回 Mono）
│   │       ├── ReactiveSecurityPolicyEvaluator.java
│   │       ├── RateLimitPolicy.java           # 速率限制策略接口
│   │       ├── RedisRateLimitPolicy.java      # Redis-based 速率限制实现
│   │       ├── IpWhitelistPolicy.java
│   │       ├── ToolAccessPolicy.java
│   │       └── TimeWindowPolicy.java
│   ├── mcp/                                  # MCP Server 层
│   │   ├── tool/
│   │   │   ├── DatabaseToolCallbackProvider.java  # 实现 ToolCallbackProvider 接口
│   │   │   ├── ToolExecutionHandler.java      # 工具执行调度器（2 协议分发）
│   │   │   ├── handler/                       # 多协议处理器
│   │   │   │   ├── ToolHandler.java           # 处理器接口
│   │   │   │   ├── HttpToolHandler.java       # HTTP 协议处理（+ Resilience4j）
│   │   │   │   └── McpNativeToolHandler.java # MCP 原生转发处理（+ Resilience4j）
│   │   └── converter/
│   │       ├── OpenApiToToolConverter.java    # OpenAPI → 基表 + 扩展表记录
│   │       └── ToolDefinitionBuilder.java     # 从映射表构建 inputSchema
│   │   └── resource/                          # Resources 能力（未来扩展）
│   │       ├── DatabaseResourceProvider.java   # 实现 ResourceSpecification 加载（预留）
│   │       └── ResourceContentProvider.java   # 动态资源内容生成接口（预留）
│   ├── gateway/                              # 网关层
│   │   ├── client/
│   │   │   ├── BackendHttpClient.java         # 响应式 HTTP 客户端
│   │   │   └── McpUpstreamClient.java         # 上游 MCP 客户端
│   │   └── model/
│   │       ├── ToolExecutionResult.java       # 工具执行结果
│   │       └── ProxyRequest.java
│   ├── management/                           # 管理层
│   │   ├── controller/
│   │   │   ├── ApiKeyController.java
│   │   │   ├── CollectionController.java      # 工具集合管理
│   │   │   ├── ToolController.java            # 工具管理
│   │   │   ├── AuthorizationController.java   # 授权管理
│   │   │   ├── PolicyController.java
│   │   │   ├── OpenApiImportController.java   # OpenAPI 导入
│   │   │   └── DashboardController.java
│   │   ├── service/
│   │   │   ├── ApiKeyManagementService.java
│   │   │   ├── CollectionManagementService.java
│   │   │   ├── ToolManagementService.java     # 含凭证加密/解密
│   │   │   ├── AuthorizationService.java
│   │   │   └── PolicyManagementService.java
│   │   └── dto/
│   │       ├── ApiKeyDto.java
│   │       ├── CollectionDto.java
│   │       ├── ToolDto.java
│   │       ├── AuthorizationDto.java
│   │       └── PolicyDto.java
│   ├── entity/                               # R2DBC 实体
│   │   ├── Client.java
│   │   ├── ApiKey.java                       # 含 key_salt、updated_at
│   │   ├── ToolCollection.java
│   │   ├── Tool.java                         # 基表实体（新增）
│   │   ├── ToolHttp.java                      # HTTP 扩展表实体（1:1）
│   │   ├── ToolMcpNative.java                # MCP 原生扩展表实体（1:1）
│   │   ├── ToolParamMapping.java             # 输入参数映射（移除 protocol 字段）
│   │   ├── ToolOutputMapping.java            # 输出参数映射（移除 protocol 字段）
│   │   ├── ClientToolCollection.java
│   │   ├── SecurityPolicyEntity.java
│   │   └── ToolInvocationLog.java            # 审计实体（新增）
│   │   ├── McpResource.java                    # 资源实体（预留，未来扩展）
│   │   └── McpResourceTemplate.java            # 资源模板实体（预留，可选）
│   ├── repository/                           # ReactiveCrudRepository
│   │   ├── ClientRepository.java
│   │   ├── ApiKeyRepository.java
│   │   ├── ToolCollectionRepository.java
│   │   ├── ToolRepository.java               # 基表 Repository（新增）
│   │   ├── ToolHttpRepository.java
│   │   ├── ToolMcpNativeRepository.java
│   │   ├── ToolParamMappingRepository.java
│   │   ├── ToolOutputMappingRepository.java
│   │   ├── ClientToolCollectionRepository.java
│   │   ├── SecurityPolicyRepository.java
│   │   ├── ToolInvocationLogRepository.java  # 审计 Repository（新增）
│   │   ├── McpResourceRepository.java        # 资源 Repository（预留）
│   │   └── McpResourceTemplateRepository.java # 资源模板 Repository（预留）
│   └── common/
│       ├── exception/
│       │   ├── GlobalExceptionHandler.java
│       │   ├── ApiKeyInvalidException.java
│       │   └── PolicyViolationException.java
│       └── util/
│           ├── KeyGenerator.java
│           ├── HashUtils.java                # HMAC-SHA256 哈希工具
│           └── CryptoUtils.java              # AES-256 凭证加密/解密工具（新增）
├── src/main/resources/
│   ├── application.yml
│   ├── application-dev.yml
│   ├── db/migration/
│   │   └── V1__init_schema.sql
│   ├── templates/                            # Thymeleaf 管理界面
│   │   ├── layout.html
│   │   ├── dashboard.html
│   │   ├── apikeys.html
│   │   ├── collections.html                  # 工具集合管理
│   │   ├── tools.html                        # 工具管理
│   │   ├── authorization.html                # 授权管理
│   │   ├── policies.html
│   │   └── import.html
│   └── static/
│       ├── css/
│       └── js/
└── src/test/java/
```

**移除的文件**：
- `entity/ToolRpc.java`、`entity/ToolGrpc.java`
- `repository/ToolRpcRepository.java`、`repository/ToolGrpcRepository.java`
- `mcp/tool/handler/RpcToolHandler.java`、`mcp/tool/handler/GrpcToolHandler.java`
- `gateway/client/RpcClient.java`
- `mcp/tool/DynamicToolRegistry.java`

**新增的文件**：
- `entity/Tool.java`（基表实体）
- `entity/ToolInvocationLog.java`（审计实体）
- `repository/ToolRepository.java`、`repository/ToolInvocationLogRepository.java`
- `mcp/tool/DatabaseToolCallbackProvider.java`（替代 DynamicToolRegistry）
- `config/CacheConfig.java`、`config/ResilienceConfig.java`、`config/ActuatorConfig.java`
- `common/util/CryptoUtils.java`（凭证加密工具）
- `security/policy/RedisRateLimitPolicy.java`（替代内存 RateLimitPolicy）

## 安全加固

### 1. 后端凭证加密存储

`backend_auth_config` 字段存储的是 AES-256 加密后的 JSON（非明文），保护后端认证敏感信息。

**实现要点**：
- 加密密钥从环境变量 `GATEWAY_ENCRYPTION_KEY` 读取（启动时校验非空）
- `CryptoUtils` 封装 AES-256-GCM 加密/解密逻辑
- `ToolManagementService` 在写入时加密、读取时解密，对上层 Controller / Handler 完全透明
- 加密格式：`{iv}:{ciphertext}`（IV 每次随机生成，附加在密文前）

```java
// CryptoUtils 核心逻辑示意
public class CryptoUtils {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private final SecretKey secretKey;  // 从 GATEWAY_ENCRYPTION_KEY 派生

    public String encrypt(String plaintext) {
        byte[] iv = generateRandomIv(12);
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(128, iv));
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(UTF_8));
        return Base64.getEncoder().encodeToString(iv) + ":" +
               Base64.getEncoder().encodeToString(ciphertext);
    }

    public String decrypt(String encrypted) {
        String[] parts = encrypted.split(":");
        byte[] iv = Base64.getDecoder().decode(parts[0]);
        byte[] ciphertext = Base64.getDecoder().decode(parts[1]);
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertext), UTF_8);
    }
}
```

### 2. API Key 哈希强化

从纯 `SHA-256(raw_key)` 升级为 `HMAC-SHA256(server_secret, raw_key)`。

**实现要点**：
- `server_secret` 从环境变量 `GATEWAY_HMAC_SECRET` 读取（启动时校验非空）
- `HashUtils` 封装 HMAC-SHA256 逻辑
- 查找仍按 `key_hash` 直接查询（HMAC 是确定性函数，相同输入始终产生相同输出）
- 新增 `key_salt` 字段存储随机 salt（用于未来迁移到 PBKDF2 时预留）

```java
// HashUtils 核心逻辑示意
public class HashUtils {
    private final byte[] hmacSecret;  // 从 GATEWAY_HMAC_SECRET 读取

    public String hashApiKey(String rawKey) {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(hmacSecret, "HmacSHA256"));
        byte[] hash = mac.doFinal(rawKey.getBytes(UTF_8));
        return HexFormat.of().formatHex(hash);  // 返回 64 字符十六进制字符串
    }
}
```

### 3. 管理控制台安全

| 安全措施 | 实现方式 |
|----------|----------|
| CSRF 防护 | Spring Security CSRF Token（`CookieCsrfTokenRepository`，Thymeleaf 自动注入 `<meta name="_csrf">`，表单自动包含 `_csrf` 隐藏字段） |
| Session 管理 | 会话超时 30 分钟，登录失败 5 次锁定 15 分钟 |
| 管理操作审计 | 所有关键操作（密钥创建/吊销、授权变更、工具增删）记录审计日志 |
| 密码策略 | 最少 12 位，包含大小写字母 + 数字 + 特殊字符，BCrypt 哈希存储 |
| 传输安全 | 生产环境强制 HTTPS（`requires-channel=https`） |

```java
// SecurityConfig CSRF 配置示意
http.csrf(csrf -> csrf
    .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
    .tokenRequestResolver(new CsrfTokenRequestAttributeResolver())
);
```

### 4. 分布式速率限制

`RateLimitPolicy` 实现改为 Redis-based，支持多实例准确限流。

**实现要点**：
- 使用 `spring-boot-starter-data-redis-reactive`（Reactive Redis 客户端）
- 算法：Redis Token Bucket / Sliding Window（Lua 脚本保证原子性）
- 单实例时自动降级为 Caffeine 内存限流（通过 `@ConditionalOnMissingBean`）
- 限流维度：按 API Key + 按工具集合 + 按工具

```
限流优先级：API Key 级别 → 工具集合级别 → 工具级别
```

```java
// RedisRateLimitPolicy 核心逻辑示意
public class RedisRateLimitPolicy implements SecurityPolicy {
    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final RateLimitConfig config;

    public Mono<PolicyResult> evaluate(SecurityContext context) {
        String key = "ratelimit:" + context.getApiKeyId() + ":" + context.getToolId();
        return redisTemplate.execute(RATE_LIMIT_SCRIPT, List.of(key),
                List.of(String.valueOf(config.getMaxRequests()),
                        String.valueOf(config.getWindowSeconds())))
            .next()
            .map(result -> (Long) result > 0
                ? PolicyResult.allowed()
                : PolicyResult.denied("Rate limit exceeded"));
    }
}
```

## Spring AI MCP API 对齐

### 1. 移除不存在的 API 概念

- **移除** `TransportContextExtractor`（Spring AI MCP 中不存在此概念）
- **移除** 自定义 `DynamicToolRegistry`（不兼容 Spring AI 的工具注册机制）

### 2. 工具注册：ToolCallbackProvider

Spring AI MCP 通过自动检测 `ToolCallbackProvider` Bean 注册工具。修订方案：

实现 `DatabaseToolCallbackProvider`（实现 `ToolCallbackProvider` 接口）：

- `getToolCallbacks()`: 启动时从 `mcp_tools` 基表加载所有 ACTIVE 工具
- 为每个工具构建 `ToolCallback`：
  - `getToolDefinition()`: 返回工具名 + description + JSON Schema（由 `ToolDefinitionBuilder` 从 `mcp_tool_param_mappings` 构建）
  - `call(toolInput, toolContext)`: 解析参数 → 鉴权校验 → 分发到 ToolHandler

```java
@Component
public class DatabaseToolCallbackProvider implements ToolCallbackProvider {

    private final ToolRepository toolRepository;
    private final ToolDefinitionBuilder toolDefinitionBuilder;
    private final ToolExecutionHandler toolExecutionHandler;

    @Override
    public ToolCallback[] getToolCallbacks() {
        List<Tool> tools = toolRepository.findAllActive().collectList().block();
        return tools.stream()
            .map(this::buildToolCallback)
            .toArray(ToolCallback[]::new);
    }

    private ToolCallback buildToolCallback(Tool tool) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
            .name(tool.getName())
            .description(tool.getDescription())
            .inputSchema(toolDefinitionBuilder.buildJsonSchema(tool.getId()))
            .build();

        return ToolCallback.builder()
            .toolDefinition(toolDefinition)
            .toolMethod((toolInput, toolContext) ->
                toolExecutionHandler.execute(tool, toolInput, toolContext)
            )
            .build();
    }
}
```

### 3. 动态工具更新

注入 `McpAsyncServer` Bean（Spring AI 自动配置提供），实现运行时工具增删：

- 新增工具：`mcpAsyncServer.addTool(AsyncToolSpecification)` → 自动触发 `tools/list_changed` 通知
- 删除工具：`mcpAsyncServer.removeTool(toolName)` → 自动触发通知
- 配置项：`spring.ai.mcp.server.tool-change-notification=true`（已默认启用）

```java
@Service
public class ToolManagementService {

    private final McpAsyncServer mcpAsyncServer;

    public Mono<Tool> createTool(ToolDto dto) {
        return saveToolToDatabase(dto)
            .doOnSuccess(tool -> {
                AsyncToolSpecification spec = buildSpecification(tool);
                mcpAsyncServer.addTool(spec).subscribe();
            });
    }

    public Mono<Void> deleteTool(Long toolId) {
        return findTool(toolId)
            .flatMap(tool -> deleteFromDatabase(toolId)
                .doOnSuccess(v -> mcpAsyncServer.removeTool(tool.getName()).subscribe()));
    }
}
```

### 4. 安全上下文传播

替代 `TransportContextExtractor` 的正确方案——使用 Reactor Context 在 WebFlux 响应式链中传播安全上下文：

```
请求流程：
1. ApiKeyAuthWebFilter 拦截 /mcp 请求
2. 验证 API Key（HMAC-SHA256，带 Caffeine 缓存）→ 构建 Authentication（含授权 Collection ID 集合）
3. 通过 ReactiveSecurityContextHolder 写入 Reactor Context
4. MCP 工具调用时，ToolCallback.call() 从 Reactor Context 读取安全上下文
5. 校验目标工具的 collection_id 是否在授权集合内
6. 授权通过 → 分发到 ToolHandler；未授权 → 返回 403 错误
```

```java
// ApiKeyAuthWebFilter 核心逻辑示意
public class ApiKeyAuthWebFilter implements WebFilter {

    private final ApiKeyReactiveAuthenticationManager authManager;
    private final Cache<String, AuthCacheEntry> authCache;  // Caffeine 缓存
    private final HashUtils hashUtils;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");
        if (apiKey == null) {
            return chain.filter(exchange);
        }

        String keyHash = hashUtils.hashApiKey(apiKey);
        AuthCacheEntry cached = authCache.getIfPresent(keyHash);
        if (cached != null) {
            return chainWithAuth(exchange, chain, cached);
        }

        return authManager.authenticate(new ApiKeyAuthenticationToken(keyHash))
            .flatMap(auth -> {
                authCache.put(keyHash, toCacheEntry(auth));
                return chainWithAuth(exchange, chain, toCacheEntry(auth));
            })
            .onErrorResume(e -> chain.filter(exchange));
    }
}
```

### 5. MCP Server 配置

`application.yml` 关键配置：

```yaml
spring:
  ai:
    mcp:
      server:
        protocol: STREAMABLE          # Streamable HTTP 传输
        type: ASYNC                   # WebFlux 响应式模式
        capabilities:
          tool: true                  # 启用工具能力
          resource: true              # 启用资源能力（框架启用，未来注册 Bean 后生效）
        tool-change-notification: true # 动态工具变更通知（默认启用）
        resource-change-notification: true # 资源变更通知（默认启用）
        streamable-http:
          mcp-endpoint: /mcp          # MCP 端点路径
  data:
    r2dbc:
      url: r2dbc:mysql://localhost:3306/mcp_gateway
      username: ${DB_USERNAME}
      password: ${DB_PASSWORD}
  flyway:
    url: jdbc:mysql://localhost:3306/mcp_gateway
    user: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}

# 自定义配置
mcp:
  gateway:
    encryption-key: ${GATEWAY_ENCRYPTION_KEY}
    hmac-secret: ${GATEWAY_HMAC_SECRET}
    auth-cache:
      ttl-minutes: 5
      max-size: 10000
    resilience:
      http-timeout-ms: 10000
      mcp-timeout-ms: 30000
      retry-default: 2
      circuit-breaker-failure-rate: 50
      circuit-breaker-wait-duration-ms: 30000

management:
  tracing:
    sampling:
      probability: 1.0
  otlp:
    tracing:
      endpoint: ${OTEL_EXPORTER_OTLP_ENDPOINT:http://localhost:4317}
  endpoints:
    web:
      exposure:
        include: health,metrics,info,prometheus
```

## Resources 能力扩展设计（预留）

> 本节描述 MCP Resources 能力的设计预留，当前不实现，但数据库表和项目结构已预留，未来可低成本扩展。

### 设计目标

Resources 让 MCP Gateway 向客户端暴露可读取的数据源，与 Tools 的"执行操作"互补。典型场景：

| 场景 | source_type | 说明 |
|------|------------|------|
| 暴露 OpenAPI 规范文档 | `TOOL_LINKED` | 导入 OpenAPI 时自动创建关联资源，LLM 可在调用工具前读取接口文档 |
| 暴露后端 API Schema | `STATIC` | 手动配置后端 API 的响应 Schema 供 LLM 理解返回值结构 |
| 暴露工具集合说明 | `STATIC` | 为每个工具集合生成概述文档 |
| 实时查询后端 API 状态 | `DYNAMIC` | 动态生成后端服务健康状态报告 |

### 与现有架构的复用

| 复用点 | 说明 |
|--------|------|
| 授权体系 | Resources 通过 `collection_id` 关联到 `mcp_tool_collections`，复用现有的客户端→集合授权逻辑 |
| 安全上下文 | `DatabaseResourceProvider` 读取 Resources 时，同样从 Reactor Context 获取安全上下文，校验集合授权 |
| 管理控制台 | 复用 Thymeleaf 管理界面框架，新增 Resources 管理页面 |
| 鉴权缓存 | 复用 Caffeine 鉴权缓存，Resources 读取同样需要 API Key 认证 |

### Spring AI 集成方式

未来实现时，通过 Spring AI MCP 的 Bean 自动检测机制注册 Resources（与 Tools 的 `ToolCallbackProvider` 机制对称）：

```java
// 未来实现（预留）
@Component
public class DatabaseResourceProvider {

    private final McpResourceRepository resourceRepository;
    private final ResourceContentProvider contentProvider;

    @Bean
    public List<McpServerFeatures.AsyncResourceSpecification> mcpResources() {
        // 从 mcp_resources 表加载所有 ACTIVE 资源
        // 为每个资源构建 AsyncResourceSpecification
        // 静态资源直接返回 content；动态资源调用 contentProvider 生成
        // 客户端调用 resources/read 时自动触发授权校验
    }
}
```

Spring AI MCP 自动配置会检测 `List<AsyncResourceSpecification>` Bean 并注册到 MCP Server。`spring.ai.mcp.server.capabilities.resource=true` 已在配置中启用，注册 Bean 后立即生效。

### 扩展实施路径

| 阶段 | 内容 | 复杂度 |
|------|------|--------|
| 第一阶段 | 实现 `mcp_resources` 表的 CRUD + `DatabaseResourceProvider` + 静态资源读取 | 低 |
| 第二阶段 | 实现 `mcp_resource_templates` 动态模板 + 参数化 URI 解析 | 中 |
| 第三阶段 | OpenAPI 导入时自动创建 `TOOL_LINKED` 类型资源 | 低 |
| 第四阶段 | 实现 `DYNAMIC` 类型资源（如实时 API 状态查询） | 中 |

## 性能与可观测性

### 1. 鉴权缓存

使用 Caffeine 缓存 API Key 鉴权结果，避免每次请求查库。

| 配置项 | 值 |
|--------|-----|
| 缓存键 | `key_hash` |
| 缓存值 | `AuthCacheEntry`（含 ApiKey 信息 + 授权 Collection ID 集合） |
| TTL | 5 分钟（可配置 `mcp.gateway.auth-cache.ttl-minutes`） |
| 最大条目 | 10000（可配置 `mcp.gateway.auth-cache.max-size`） |
| 缓存失效 | Key 吊销 / 授权变更时主动清除对应缓存条目 |
| 多实例 | 可选 Redis 缓存层（通过 Redis Pub/Sub 广播失效通知） |

```java
@Configuration
public class CacheConfig {

    @Bean
    public Cache<String, AuthCacheEntry> authCache(
            @Value("${mcp.gateway.auth-cache.ttl-minutes:5}") int ttlMinutes,
            @Value("${mcp.gateway.auth-cache.max-size:10000}") int maxSize) {
        return Caffeine.newBuilder()
            .expireAfterWrite(ttlMinutes, TimeUnit.MINUTES)
            .maximumSize(maxSize)
            .recordStats()
            .build();
    }
}
```

### 2. 下游调用容错（Resilience4j）

| 容错机制 | 配置 | 说明 |
|----------|------|------|
| 超时 | HTTP: 10s, MCP: 30s | 每个协议 Handler 配置默认超时，可按工具覆盖（`mcp_tools.timeout_ms`） |
| 重试 | 默认 2 次 | 仅对网络错误重试（`mcp_tools.retry_count`） |
| 熔断器 | 失败率 50%，熔断 30s | 按工具维度配置（`mcp_tools.circuit_breaker_enabled`） |

配置存储在 `mcp_tools` 表的 `timeout_ms`、`retry_count`、`circuit_breaker_enabled` 字段中，运行时动态读取。

```java
@Configuration
public class ResilienceConfig {

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
            .failureRateThreshold(50.0f)
            .waitDurationInOpenState(Duration.ofSeconds(30))
            .slidingWindowSize(10)
            .minimumNumberOfCalls(5)
            .build());
    }

    @Bean
    public RetryRegistry retryRegistry() {
        return RetryRegistry.of(RetryConfig.custom()
            .maxAttempts(3)
            .retryOnException(this::isNetworkError)
            .build());
    }

    @Bean
    public TimeLimiterRegistry timeLimiterRegistry() {
        return TimeLimiterRegistry.of(TimeLimiterConfig.custom()
            .timeoutDuration(Duration.ofSeconds(10))
            .build());
    }
}
```

```java
// HttpToolHandler 容错执行示意
public class HttpToolHandler implements ToolHandler<ToolHttp> {

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;

    @Override
    public Mono<ToolExecutionResult> execute(Tool tool, ToolHttp httpConfig, Map<String, Object> input) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(
            "tool_" + tool.getId(),
            buildCircuitBreakerConfig(tool)
        );

        return Mono.fromCallable(() -> doHttpRequest(httpConfig, input))
            .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
            .transformDeferred(RetryOperator.of(retryRegistry.retry("tool_" + tool.getId())))
            .timeout(Duration.ofMillis(tool.getTimeoutMs()))
            .onErrorResume(e -> Mono.just(ToolExecutionResult.failed(e.getMessage())));
    }
}
```

### 3. Actuator + Micrometer

**依赖**：`spring-boot-starter-actuator` + `micrometer-registry-prometheus`

**暴露端点**：`/actuator/health`、`/actuator/metrics`、`/actuator/info`、`/actuator/prometheus`

**自定义指标**：

| 指标名称 | 类型 | 标签 | 说明 |
|----------|------|------|------|
| `mcp.tool.invocation.count` | Counter | `tool_name`, `protocol`, `status` | 工具调用次数计数 |
| `mcp.tool.invocation.duration` | Timer / Histogram | `tool_name`, `protocol` | 工具调用耗时分布 |
| `mcp.auth.success.count` | Counter | `client_id` | 鉴权成功次数 |
| `mcp.auth.failure.count` | Counter | `reason` | 鉴权失败次数（invalid_key / expired / revoked） |
| `mcp.tools.registered.count` | Gauge | `protocol` | 当前注册的工具数量 |
| `mcp.auth.cache.hit.rate` | Gauge | - | 鉴权缓存命中率 |
| `mcp.circuit.breaker.state` | Gauge | `tool_name` | 熔断器状态（0=closed, 1=open, 2=half_open） |

```java
@Configuration
public class ActuatorConfig {

    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags() {
        return registry -> registry.config().commonTags("application", "mcp-gateway");
    }
}
```

### 4. 链路追踪

**依赖**：`micrometer-tracing-bridge-otel` + OpenTelemetry SDK

| 追踪能力 | 实现 |
|----------|------|
| Request ID 生成 | 自动生成 `X-Request-ID`，在 Gateway → 下游服务间传播 |
| 工具调用 Span | `mcp.tool.call`（包含 `tool_name`、`protocol`、`status` 标签） |
| 鉴权 Span | `mcp.auth.verify`（包含 `client_id`、`result` 标签） |
| 下游调用 Span | `mcp.backend.call`（包含 `endpoint`、`method` 标签） |
| Trace 传播 | 通过 W3C Trace Context（`traceparent` Header）传播到下游 MCP Server |

## OpenAPI 导入

### 导入流程

OpenAPI 导入仅生成 `mcp_tools`（基表）+ `mcp_tools_http`（扩展表）+ `mcp_tool_param_mappings` 记录。

1. 管理员上传 OpenAPI JSON/YAML 或提供 URL
2. `OpenApiToToolConverter` 使用 `swagger-parser-v3` 解析规范
3. 创建或选择 `mcp_tool_collections`（指定命名空间）
4. 解析 OpenAPI `securitySchemes`，映射到 `backend_auth_type` + 加密后的 `backend_auth_config`
5. 遍历每个 Path+Method，生成记录：
   - **`mcp_tools` 基表**：`name`=`{namespace}{operationId 或 path_method}`，`protocol`=`HTTP`，`description`=从 summary + description 生成
   - **`mcp_tools_http` 扩展表**：`endpoint`=servers.url + path，`http_method`=OpenAPI operation 的 HTTP method，`backend_auth_type`/`backend_auth_config` 从 securitySchemes 映射
   - **`mcp_tool_param_mappings`**：为每个参数创建映射记录
6. 批量保存到数据库（R2DBC）
7. 导入后调用 `mcpAsyncServer.addTool()` 动态注册新工具

### `ToolDefinitionBuilder` 构建逻辑

从 `mcp_tool_param_mappings` 构建 JSON Schema（移除 protocol 维度，仅按 `tool_id` 查询）：

```java
@Component
public class ToolDefinitionBuilder {

    private final ToolParamMappingRepository paramMappingRepository;

    public String buildJsonSchema(Long toolId) {
        return paramMappingRepository.findByToolId(toolId)
            .collectList()
            .map(mappings -> {
                ObjectNode schema = JsonNodeFactory.instance.objectNode();
                schema.put("type", "object");
                ObjectNode properties = schema.putObject("properties");
                ArrayNode required = schema.putArray("required");

                for (ToolParamMapping m : mappings) {
                    ObjectNode prop = properties.putObject(m.getMcpParamName());
                    prop.put("type", m.getParamType());
                    if (m.getParamDescription() != null) {
                        prop.put("description", m.getParamDescription());
                    }
                    if (m.getParamConstraints() != null) {
                        mergeConstraints(prop, m.getParamConstraints());
                    }
                    if (m.isRequired()) {
                        required.add(m.getMcpParamName());
                    }
                }
                return schema.toString();
            })
            .block();
    }
}
```

### securitySchemes 映射规则

| OpenAPI securityScheme 类型 | `backend_auth_type` | `backend_auth_config`（加密前 JSON） |
|---------------------------|---------------------|--------------------------------------|
| `http` + `scheme: bearer` | `BEARER` | `{"token":"${bearer_token}"}` |
| `http` + `scheme: basic` | `BASIC` | `{"username":"${user}","password":"${pass}"}` |
| `apiKey` | `API_KEY` | `{"header":"X-API-Key","value":"${key}"}` |
| 无 securitySchemes | `NONE` | NULL |

## 实施任务

### Task 1: 项目初始化与构建配置

**目标**：搭建 Maven 项目骨架，配置 WebFlux + R2DBC 核心依赖

**关键文件**：`pom.xml`, `McpGatewayApplication.java`, `application.yml`

**实现内容**：
- 创建 `pom.xml`，引入 Spring Boot 3.5.x parent + Spring AI 1.1.x BOM
- 核心依赖：
  - `spring-boot-starter-webflux`（响应式 Web）
  - `spring-boot-starter-security`（Reactive Security）
  - `spring-boot-starter-data-r2dbc`（响应式数据库）
  - `spring-boot-starter-validation`（参数校验）
  - `spring-boot-starter-thymeleaf`（管理界面）
  - `spring-ai-starter-mcp-server-webflux`（MCP Server - WebFlux）
  - `spring-ai-mcp-annotations`（MCP 注解）
  - R2DBC 驱动：`r2dbc-mysql` 或 `r2dbc-postgresql`
  - `flyway-core` + `flyway-mysql`（JDBC 执行迁移）
  - `swagger-parser-v3`（OpenAPI 解析）
  - `caffeine`（本地缓存）
  - `resilience4j-reactor` + `resilience4j-circuitbreaker` + `resilience4j-retry` + `resilience4j-timelimiter`（容错）
  - `spring-boot-starter-actuator` + `micrometer-registry-prometheus`（监控）
  - `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`（链路追踪）
  - `spring-boot-starter-data-redis-reactive`（Redis 限流/缓存）
  - Lombok
- `application.yml`：R2DBC 连接、Flyway JDBC 配置、MCP Server 配置（protocol=STREAMABLE, type=ASYNC）、Redis 配置、加密密钥配置
- 创建启动类
- **移除**：`grpc-stub` + `grpc-protobuf`（不再支持 gRPC 协议）

### Task 2: 数据库 Schema 与 R2DBC 实体

**目标**：创建 11 张表的 Flyway 迁移脚本和 R2DBC 实体

**关键文件**：`db/migration/V1__init_schema.sql`, `entity/*.java`, `repository/*.java`

**实现要点**：
- Flyway 迁移脚本创建全部 11 张表 + 索引 + 外键（含上述 DDL）
- R2DBC 实体使用 `@Table` + `@Id`（Spring Data R2DBC 注解）
- Repository 继承 `ReactiveCrudRepository<T, Long>`，方法返回 `Mono<T>` / `Flux<T>`
- API Key 存储使用 HMAC-SHA256 哈希 + key_salt
- `Tool` 基表实体包含公共字段（name, description, protocol, status, timeout_ms, retry_count, circuit_breaker_enabled）
- `ToolHttp` / `ToolMcpNative` 为 1:1 扩展表实体，通过 `tool_id` 关联
- `ToolInvocationLog` 为审计实体
- `backend_auth_config` 字段使用 String 存储，服务层负责加密/解密
- 协议表无 input_schema/output_schema，由映射表动态构建

### Task 3: 安全框架 - 响应式 API Key 认证 + 集合授权 + 凭证加密

**目标**：实现 API Key 认证（HMAC-SHA256）+ 工具集合授权校验 + 后端凭证加密

**关键文件**：`security/filter/ApiKeyAuthWebFilter.java`, `security/manager/ApiKeyReactiveAuthenticationManager.java`, `config/SecurityConfig.java`, `common/util/CryptoUtils.java`, `common/util/HashUtils.java`

**认证+授权流程**：
1. 请求携带 `X-API-Key` → `ApiKeyAuthWebFilter` 提取
2. `HashUtils` 计算 `HMAC-SHA256(server_secret, raw_key)` 得到 `key_hash`
3. 先查 Caffeine 鉴权缓存（`key_hash → AuthCacheEntry`）
4. 缓存未命中 → `ApiKeyReactiveAuthenticationManager` 通过 R2DBC 查询：
   - 验证 API Key（HMAC 哈希比对、过期、状态）
   - 获取 Key 所属 Client
   - 查询 `mcp_client_tool_collections` 获取该 Client 授权的所有工具集合 ID
5. 构建 `ApiKeySecurityContext`，包含 Client 信息 + 授权的 Collection ID 集合
6. 通过 `ReactiveSecurityContextHolder` 写入 Reactor Context
7. **凭证加密**：`CryptoUtils` 实现 AES-256-GCM 加密/解密，`ToolManagementService` 在写入 `backend_auth_config` 时加密、读取时解密

### Task 4: 可扩展安全策略框架（Redis 限流）

**目标**：设计插件式安全策略架构，速率限制改为 Redis-based

**关键文件**：`security/policy/SecurityPolicy.java`（接口）及各策略实现, `security/policy/RedisRateLimitPolicy.java`

**策略接口设计**：
```java
public interface SecurityPolicy {
    String getType();
    Mono<PolicyResult> evaluate(SecurityContext context);  // 返回 Mono
}
```

**策略实现**：
- `RedisRateLimitPolicy`：Redis-based 速率限制（Token Bucket / Sliding Window，Lua 脚本保证原子性），单实例降级为 Caffeine 内存限流
- `IpWhitelistPolicy`：IP 白名单/黑名单
- `ToolAccessPolicy`：工具级别访问控制（补充集合授权的细粒度控制）
- `TimeWindowPolicy`：时间段访问限制

**扩展机制**：新策略实现 `SecurityPolicy` 接口 + 注册 Bean 即可接入

### Task 5: MCP Server 核心配置 + ToolCallbackProvider

**目标**：配置 MCP Server + 实现 DatabaseToolCallbackProvider

**关键文件**：`config/McpServerConfig.java`, `mcp/tool/DatabaseToolCallbackProvider.java`

**配置内容**：
- `spring.ai.mcp.server.protocol=STREAMABLE`
- `spring.ai.mcp.server.type=ASYNC`（WebFlux 响应式模式）
- `spring.ai.mcp.server.capabilities.tool=true`
- `spring.ai.mcp.server.tool-change-notification=true`
- `spring.ai.mcp.server.streamable-http.mcp-endpoint=/mcp`
- `DatabaseToolCallbackProvider` 实现 `ToolCallbackProvider` 接口：
  - `getToolCallbacks()`：启动时从 `mcp_tools` 基表加载所有 ACTIVE 工具
  - 为每个工具构建 `ToolCallback`（ToolDefinition + call 方法）
  - `ToolDefinitionBuilder` 从 `mcp_tool_param_mappings` 构建 inputSchema（仅按 tool_id 查询）
  - `call()` 方法从 Reactor Context 读取安全上下文 → 校验 collection_id 授权 → 分发到 ToolHandler

### Task 6: 多协议工具执行层（2 协议 + Resilience4j）

**目标**：实现工具执行调度器 + 2 种协议处理器（含容错）

**关键文件**：`mcp/tool/ToolExecutionHandler.java`, `mcp/tool/handler/*.java`, `gateway/client/*.java`, `config/ResilienceConfig.java`

**ToolHandler 接口设计**：
```java
public interface ToolHandler<T> {
    String getProtocol();                              // HTTP / MCP_NATIVE
    Mono<ToolExecutionResult> execute(Tool tool, T toolConfig, Map<String, Object> input);
}
```

**2 种协议处理器**：

| 处理器 | 协议 | 实现 |
|--------|------|------|
| `HttpToolHandler` | HTTP | 读取 `mcp_tools_http` + `mcp_tool_param_mappings`，将 MCP 参数名转为后端参数名并按 param_location 分发到 path/query/header/body；使用 WebClient + Resilience4j（超时/重试/熔断）；记录审计日志 |
| `McpNativeToolHandler` | MCP_NATIVE | 使用 MCP Client SDK 连接上游 MCP Server，转发工具调用；Resilience4j 容错；记录审计日志 |

**执行流程**：
1. MCP Client 调用工具 → `ToolCallback.call()` → `ToolExecutionHandler` 接收
2. 从 Reactor Context 读取安全上下文，校验 collection_id 授权
3. 从 `mcp_tools` 基表获取工具配置（含 timeout_ms, retry_count, circuit_breaker_enabled）
4. 按 `protocol` 字段分发到对应 Handler
5. Handler 加载协议扩展表 + 参数映射表，构建调用请求
6. 使用 Resilience4j 包装下游调用（CircuitBreaker + Retry + TimeLimiter）
7. 返回结果转换为 MCP 工具返回值
8. 异步写入 `tool_invocation_logs` 审计记录

### Task 7: 动态工具注册与 OpenAPI 导入

**目标**：DatabaseToolCallbackProvider + McpAsyncServer 动态注册 + OpenAPI 导入

**关键文件**：`mcp/tool/DatabaseToolCallbackProvider.java`, `mcp/converter/OpenApiToToolConverter.java`, `management/service/ToolManagementService.java`

**动态工具注册**：
- 应用启动时 `DatabaseToolCallbackProvider.getToolCallbacks()` 从 `mcp_tools` 基表加载所有 ACTIVE 工具
- 运行时新增工具：`ToolManagementService.createTool()` → 保存到数据库 → `mcpAsyncServer.addTool(AsyncToolSpecification)` → 自动触发 `tools/list_changed` 通知
- 运行时删除工具：`ToolManagementService.deleteTool()` → 从数据库删除（级联删除扩展表和映射表）→ `mcpAsyncServer.removeTool(toolName)` → 自动触发通知

**OpenAPI 导入流程**：
1. 管理员上传 OpenAPI JSON/YAML 或提供 URL
2. `OpenApiToToolConverter` 使用 `swagger-parser-v3` 解析规范
3. 创建或选择 `mcp_tool_collections`（指定命名空间）
4. 解析 `securitySchemes` → 映射到 `backend_auth_type` + 加密后的 `backend_auth_config`
5. 遍历每个 Path+Method，生成：
   - `mcp_tools` 基表记录（`protocol=HTTP`）
   - `mcp_tools_http` 扩展表记录（endpoint + http_method + backend_auth_*）
   - `mcp_tool_param_mappings` 参数映射记录
6. 批量保存到数据库（R2DBC）
7. 导入后调用 `mcpAsyncServer.addTool()` 动态注册新工具
8. `ToolDefinitionBuilder` 从 `mcp_tool_param_mappings` 构建 JSON Schema（仅按 tool_id 查询，移除 protocol 维度）

### Task 8: 管理 REST API（响应式）

**目标**：提供完整的管理接口

**管理 API 端点**：

| 方法 | 路径 | 功能 |
|------|------|------|
| GET/POST/PUT/DELETE | `/manage/api-keys` | API 密钥 CRUD |
| GET/POST/PUT/DELETE | `/manage/collections` | 工具集合 CRUD |
| GET/POST/PUT/DELETE | `/manage/tools` | 工具 CRUD（支持手动注册 HTTP / MCP_NATIVE 工具） |
| GET/POST/DELETE | `/manage/authorizations` | 客户端-集合授权管理 |
| GET/POST/PUT | `/manage/policies` | 安全策略管理 |
| POST | `/manage/openapi/import` | OpenAPI 导入（写入基表 + 扩展表 + 映射表） |
| GET | `/manage/tools/list` | 当前已注册的 MCP 工具列表 |

**管理认证**：独立 Basic Auth，与 API Key 认证分离。Controller 方法返回 `Mono<ResponseEntity<T>>`。**移除** RPC/gRPC 工具管理端点。

### Task 9: Web 管理控制台（含 CSRF 防护）

**目标**：Thymeleaf + Bootstrap 5 管理界面，含 CSRF 防护

**页面设计**：
- **仪表盘** (`/console`)：统计概览（工具数量、调用量、错误率、熔断状态）
- **API 密钥管理** (`/console/api-keys`)：密钥 CRUD、吊销
- **工具集合管理** (`/console/collections`)：集合 CRUD、查看集合下工具
- **工具管理** (`/console/tools`)：工具列表、手动添加 HTTP/MCP_NATIVE 工具、编辑 config
- **授权管理** (`/console/authorization`)：客户端→集合授权矩阵
- **OpenAPI 导入** (`/console/import`)：上传/URL 导入、预览生成的工具、确认
- **安全策略** (`/console/policies`)：策略 CRUD

**CSRF 防护**：
- Spring Security CSRF Token（`CookieCsrfTokenRepository`）
- Thymeleaf 自动注入 `<meta name="_csrf">` 和 `<meta name="_csrf_header">`
- 所有 POST/PUT/DELETE 表单自动包含 `_csrf` 隐藏字段
- AJAX 请求从 meta 标签读取 CSRF Token 并添加到 Header

### Task 10: 集成测试与配置完善

**目标**：使用 Testcontainers + 真实 MySQL 进行集成测试

**测试内容**：
- 单元测试：API Key 验证（HMAC-SHA256）、集合授权校验、安全策略评估、OpenAPI 解析、凭证加密/解密（`StepVerifier`）
- 集成测试：MCP 工具调用全链路（`WebTestClient` + Testcontainers MySQL）
- 多协议测试：HTTP 工具调用 + MCP 原生转发
- 审计验证：工具调用后 `tool_invocation_logs` 表有正确记录
- 级联删除验证：删除 `mcp_tools` 记录后，扩展表和映射表记录自动删除
- 熔断验证：模拟下游故障，验证熔断器打开和恢复
- 配置 `application-dev.yml`（含 Testcontainers MySQL R2DBC 配置）
- 提供示例 OpenAPI 规范文件

## 验证方案

1. **启动验证**：`mvn spring-boot:run` 正常启动，Actuator `/actuator/health` 返回 UP
2. **MCP 连接**：MCP Inspector 连接 `http://localhost:8080/mcp`，`tools/list` 返回基表中注册的工具
3. **认证+授权验证**：无 Key 返回 401；有 Key 但无集合授权返回 403；有授权正常调用
4. **HTTP 工具调用**：测试 path/query/header/body 参数映射正确转换
5. **MCP 原生转发**：测试上游 MCP Server 工具转发
6. **动态注册**：通过管理 API 新增工具后，MCP Client 收到 `tools/list_changed` 通知
7. **OpenAPI 导入**：上传规范后验证 `mcp_tools` + `mcp_tools_http` + `mcp_tool_param_mappings` 写入 + 动态注册
8. **凭证加密**：数据库中 `backend_auth_config` 字段为密文
9. **限流验证**：配置 Redis 限流，超限请求被拒绝
10. **熔断验证**：模拟下游故障，验证熔断器打开和恢复
11. **审计验证**：工具调用后 `tool_invocation_logs` 表有记录
12. **指标验证**：`/actuator/metrics/mcp.tool.invocation.count` 返回调用量
13. **级联删除**：删除 `mcp_tools` 记录后，扩展表和映射表记录自动删除
14. **响应式验证**：确认全链路 `Mono`/`Flux`，无阻塞调用

## 关键技术决策

| 决策点 | 选择 | 理由 |
|--------|------|------|
| Web 框架 | Spring WebFlux | 全链路非阻塞，网关高并发优势 |
| MCP 传输 | Streamable HTTP (WebFlux) | 远程部署推荐方案 |
| 数据库访问 | Spring Data R2DBC | 响应式，与 WebFlux 契合 |
| 工具模型 | `mcp_tools` 基表 + 1:1 协议扩展表 | 消除多态关联反模式，基表统一管理公共属性，级联删除 |
| 参数模型 | `mcp_tool_param_mappings` + `mcp_tool_output_mappings` | 替代 input_schema/output_schema，动态构建 |
| 授权粒度 | 客户端→工具集合级别 | 管理简单，集合内工具自动授权 |
| 安全上下文 | Reactor Context | WebFlux 响应式传播，替代不存在的 TransportContextExtractor |
| 鉴权缓存 | Caffeine + 可选 Redis | 避免每次请求查库，5 分钟 TTL |
| 下游容错 | Resilience4j | 超时/重试/熔断，按工具维度配置 |
| 监控 | Actuator + Micrometer | 指标暴露和链路追踪 |
| 链路追踪 | micrometer-tracing-bridge-otel | OpenTelemetry 标准，W3C Trace Context 传播 |
| 凭证加密 | AES-256-GCM | 保护后端认证敏感信息 |
| API Key 哈希 | HMAC-SHA256 | 确定性函数可按 key_hash 直接查询，密钥从环境变量读取 |
| 限流 | Redis-based（降级 Caffeine） | 多实例准确限流，单实例内存降级 |
| OpenAPI 导入 | 解析后直接写入 `mcp_tools` + `mcp_tools_http` + `mcp_tool_param_mappings` | 无需单独存储规范，导入即生效 |
| 安全认证 | API Key + 可扩展策略框架 | 接口可扩展 JWT/HMAC |
| 管理界面 | Thymeleaf + Bootstrap 5 | WebFlux 兼容，无构建工具链，CSRF 自动注入 |
| HTTP 客户端 | Spring WebClient | 原生响应式 |
| OpenAPI 解析 | swagger-parser-v3 | 官方解析库 |
| 审计 | `tool_invocation_logs` 表 | 每次调用记录，支持可观测性和问题排查 |
| Resources（预留） | `mcp_resources` + `mcp_resource_templates` 表 | 结构与 Tools 对称，复用授权体系，未来低成本扩展 |
