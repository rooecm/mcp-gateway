---
kind: configuration_system
name: Spring Boot 配置体系与环境分层
category: configuration_system
scope:
    - '**'
source_files:
    - src/main/resources/application.yml
    - src/main/resources/application-dev.yml
    - src/main/java/com/mcpgateway/config/SecurityConfig.java
    - src/main/java/com/mcpgateway/config/ResilienceConfig.java
    - src/main/java/com/mcpgateway/config/WebClientConfig.java
    - src/main/java/com/mcpgateway/config/ClusterRedisConfig.java
    - src/main/java/com/mcpgateway/McpGatewayApplication.java
---

## 1. 使用的系统与框架
- **Spring Boot 3 + WebFlux**：通过 `application.yml` 与 `@Configuration`/`@Value` 完成全部运行时配置。
- **Spring AI MCP Server**：在 `spring.ai.mcp.server.*` 下声明 MCP 协议、端点与能力，并通过 `autoconfigure.exclude` 禁用默认传输，改用自定义 Redis 共享传输。
- **Resilience4j**：通过 `mcp.gateway.resilience.*` 属性注入 CircuitBreaker / Retry 注册表。
- **R2DBC/H2 + Flyway**：数据库连接与迁移脚本位置由 `spring.r2dbc.*` 与 `spring.flyway.*` 控制。
- **Redis（Reactive）**：集群会话与工具同步使用 Spring Data Reactive Redis，序列化策略在 `ClusterRedisConfig` 中显式指定为 String。

## 2. 关键文件与包
- 配置文件
  - `src/main/resources/application.yml`：全局默认配置，包含 server、MCP、R2DBC、Flyway、Redis、Actuator、logging 等。
  - `src/main/resources/application-dev.yml`：dev profile 覆盖（当前仅开启 Flyway clean）。
- Java 配置类（`com.mcpgateway.config`）
  - `SecurityConfig.java`：三层 SecurityWebFilterChain（console/manage/default），admin 凭据来自 `mcp.gateway.admin.*`。
  - `ResilienceConfig.java`：CircuitBreakerRegistry / RetryRegistry 默认策略，参数来自 `mcp.gateway.resilience.*`。
  - `WebClientConfig.java`：全局 WebClient.Builder 默认 Accept 头与 16MB 缓冲。
  - `ClusterRedisConfig.java`：为集群组件提供 `ReactiveRedisTemplate<String,String>`。
  - `ClusterTransportConfig.java`、`CacheConfig.java`、`R2dbcConfig.java`、`ActuatorConfig.java`：其他领域配置。
- 启动类
  - `McpGatewayApplication.java`：标准 `@SpringBootApplication`，无额外 bootstrap 逻辑。

## 3. 架构与约定
- **单一 YAML 源 + Profile 覆盖**：所有可运行参数集中在 `application.yml`，按环境通过 `application-{profile}.yml` 覆盖；未显式设置 profile 时 dev 行为与默认一致。
- **命名空间前缀 `mcp.gateway.*`**：业务相关配置统一以该前缀组织，如：
  - `mcp.gateway.encryption-key` / `mcp.gateway.hmac-secret`：加解密与签名密钥。
  - `mcp.gateway.auth-cache.*`：认证缓存 TTL 与容量。
  - `mcp.gateway.cluster.session-ttl`、`cluster.transport.*`：集群会话与传输行为。
  - `mcp.gateway.resilience.*`：重试与熔断阈值。
  - `mcp.gateway.admin.username/password`：控制台管理员账号。
- **环境变量注入**：敏感项通过 `${ENV:default}` 语法从系统环境变量读取，例如 `GATEWAY_ENCRYPTION_KEY`、`GATEWAY_HMAC_SECRET`，便于容器化部署。
- **自动装配排除**：通过 `spring.autoconfigure.exclude` 显式关闭 Spring AI 的默认 MCP HTTP 传输，确保 `ClusterTransportConfig` 提供的 `RedisSharedTransportProvider` 成为唯一提供者。
- **安全边界分层**：Security 按路径段划分三个 FilterChain，API Key 鉴权完全脱离 Spring Security 过滤器链，由 `ApiKeyAuthWebFilter` 独立处理。

## 4. 开发者应遵循的规则
- **新增配置项**：统一放在 `application.yml` 的 `mcp.gateway.*` 命名空间下，并为每个键提供合理默认值（`${...:default}` 或 `@Value(...:default)`）。
- **敏感信息**：必须通过环境变量注入，禁止在仓库中硬编码明文密码或密钥。
- **Profile 管理**：不同环境的差异通过 `application-{profile}.yml` 覆盖，不要修改 `application.yml` 中的生产默认值。
- **Bean 配置**：领域相关的配置放入对应 `config/*Config.java`，使用 `@Value` 注入而非直接读 `Environment`。
- **MCP 扩展**：如需替换或增强 MCP 传输/路由，沿用“排除默认自动装配 + 自定义 `@Configuration` 暴露 Bean”的模式。