# AGENTS.md — MCP Gateway 开发入口指南

> 面向 AI 编码代理与新成员的项目速览。深入细节请查阅文末的文档链接。

## 项目定位

MCP Gateway 是一个基于 **Spring Boot 3.5.15 + Java 21 + WebFlux（全响应式）** 的
MCP（Model Context Protocol）网关：将 HTTP API / MCP Native 工具统一注册为 MCP 工具，
对外通过 `/mcp` 端点提供 SSE/Streamable HTTP 传输，内置 API Key 认证、安全策略引擎、
Redis 集群会话共享与工具同步，并提供管理控制台（Thymeleaf + Vue3 前端）。

- 协议引擎：MCP 官方 SDK `io.modelcontextprotocol.sdk:mcp:0.17.0`（正在按端口适配器方案解耦，见 docs）
- 持久化：Spring Data R2DBC + MySQL 8.0 + Flyway 迁移
- 缓存/消息：Caffeine（本地）、Redis 7（集群会话、限流、Pub/Sub）
- 韧性：Resilience4j 2.3.0（熔断/重试）

## 模块职责

| 模块 | 职责 | 关键内容 |
|------|------|----------|
| `mcp-gateway-common` | 公共基础层 | 异常体系、协议 POJO、工具类、安全上下文（`ApiKeySecurityContext`）、Actuator/WebClient 配置 |
| `mcp-gateway-dal` | 数据访问层 | 12 个实体与 Repository（ApiKey/Client/Tool/ToolCollection 等）、R2DBC 配置、Flyway 脚本 `db/migration/V1~V3`、`ToolRegistrationPort` 端口 |
| `mcp-gateway-server` | 网关核心 | 工具注册/执行（`tool/`）、传输层（`transport/`：McpController、SseSessionTransport）、集群会话（`session/`）、集群同步（`sync/`）、安全认证与策略（`security/`）、各类 Config |
| `mcp-gateway-admin` | 管理后台 | 14 个 Controller（REST `/manage/*` + 控制台 `/console/*`）、管理 Service、DTO、OpenAPI 导入（Swagger Parser）、Thymeleaf 模板 |
| `mcp-gateway-bootstrap` | 启动装配 | `McpGatewayApplication` 入口、`application.yml` 配置（端口 8080）、聚合 server + admin |
| `mcp-gateway-ui` | 前端（非 Maven 模块） | Soybean Admin 模板（Vue3 + Vite8 + TS + NaiveUI + UnoCSS），pnpm workspace |

依赖方向（单向，禁止反向）：`common ← dal ← server / admin ← bootstrap`。
所有第三方依赖版本统一在根 `pom.xml` 的 `properties` / `dependencyManagement` 中声明，子模块不写版本号。

## 常用命令

### 后端（根目录执行）

```bash
# 启动基础设施（MySQL 8.0 + Redis 7）
docker-compose up -d

# 全量构建（编译 5 个 Maven 模块）
mvn clean install

# 跳过测试构建
mvn clean install -DskipTests

# 运行全部测试 / 单模块测试
mvn test
mvn test -pl mcp-gateway-server

# 启动应用（监听 8080）
mvn spring-boot:run -pl mcp-gateway-bootstrap

# PMD 静态检查（规则集 pmd-ruleset.xml）
mvn pmd:check
```

### 前端（`mcp-gateway-ui/` 目录，要求 Node ≥ 20.19、pnpm ≥ 10.5）

```bash
pnpm i              # 安装依赖
pnpm dev            # 开发（test 模式）
pnpm build          # 生产构建
pnpm typecheck      # vue-tsc 类型检查
pnpm lint           # oxlint + eslint
```

### 测试位置

- `mcp-gateway-server/src/test/java/com/mcpgateway/session/`（集群会话，2 个测试类）
- `mcp-gateway-server/src/test/java/com/mcpgateway/transport/`（传输层，2 个测试类）

## ⚠️ 高风险区域

修改以下区域前务必先阅读相关文档并运行现有测试：

| 区域 | 位置 | 风险说明 |
|------|------|----------|
| **安全策略引擎** | `mcp-gateway-server/.../security/policy/` | 8 个类：`SecurityPolicy` 接口、`ReactiveSecurityPolicyEvaluator`、IP 白名单/Redis 限流/时间窗口/工具访问策略。改动直接影响鉴权结果，可能导致越权或全量拒绝 |
| **API Key 认证链** | `security/filter/ApiKeyAuthWebFilter`、`security/manager/ApiKeyReactiveAuthenticationManager` | 拦截所有 `/mcp/**` 请求；认证缓存（Caffeine，TTL 5min）失效逻辑易出错 |
| **集群传输/会话** | `session/`（RedisSessionRegistry、RedisSharedSessionManager、RedisSharedTransportProvider）、`transport/`（SseSessionTransport、McpTransportRequestProcessor） | SSE 长连接 + Redis 跨节点会话（TTL 3600s），并发与时序敏感，改动必须跑 session/transport 测试 |
| **集群工具同步** | `sync/`（ClusterToolSyncPublisher/Listener） | Redis Pub/Sub 广播工具注册/注销，出错会导致多节点工具列表不一致 |
| **Flyway 迁移** | `mcp-gateway-dal/src/main/resources/db/migration/` | 已发布的 V1~V3 脚本**禁止修改**，变更只能新增 Vn 脚本 |
| **密钥配置** | `application.yml` 中 `mcp.gateway.encryption-key` / `hmac-secret` | 生产环境必须通过环境变量 `GATEWAY_ENCRYPTION_KEY` / `GATEWAY_HMAC_SECRET` 注入，勿提交真实密钥 |

## 编码约定

- 全响应式栈：源码禁止阻塞调用，返回 `Mono`/`Flux`；Lombok 统一 `provided` 作用域
- SDK 解耦纪律：业务代码面向端口（如 `ToolRegistrationPort`），SDK 类型转换集中在 `tool/adapter/` 子包，禁止引入 `org.springframework.ai.*` API
- admin 与 server 同为 WebFlux 技术栈，不要引入 spring-boot-starter-web（WebMVC）

## 深入文档

- [MCP Gateway 系统实现方案](docs/MCP_Gateway_系统实现方案.md) — 整体架构与设计细节
- [MCP SDK 解耦实施计划](docs/MCP_SDK_解耦实施计划.md) — 端口适配器 + 防腐层的 5 阶段解耦路线
- [前端 README](mcp-gateway-ui/README.md) — Soybean Admin 模板说明
- `.qoder/repowiki/zh/` — 仓库知识库（模块架构、内容目录）
