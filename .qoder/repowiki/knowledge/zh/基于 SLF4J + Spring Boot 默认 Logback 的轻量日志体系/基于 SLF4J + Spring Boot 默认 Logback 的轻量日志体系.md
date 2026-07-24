---
kind: logging_system
name: 基于 SLF4J + Spring Boot 默认 Logback 的轻量日志体系
category: logging_system
scope:
    - '**'
source_files:
    - src/main/resources/application.yml
    - src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java
    - src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java
    - src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java
    - src/main/java/com/mcpgateway/cluster/ClusterNodeId.java
---

## 1. 使用的框架与工具
- 日志门面：SLF4J（`org.slf4j.Logger` / `LoggerFactory`）
- 实现：Spring Boot 3.x 默认集成 Logback，未引入 log4j2、logstash-logback-encoder、Micrometer Logging 等第三方扩展。
- 配置方式：通过 `application.yml` 中的 `logging.level.*` 控制包级日志级别，未提供独立的 `logback-spring.xml`/`logback.xml` 自定义文件。

## 2. 关键文件与位置
- 日志级别配置：`src/main/resources/application.yml`（第 89–93 行）
- 代码中使用点：集中在 `cluster` 包下，如 `ClusterToolSyncListener.java`、`ClusterToolSyncPublisher.java`、`RedisSessionRegistry.java`、`ClusterNodeId.java` 等，均使用 `private static final Logger log = LoggerFactory.getLogger(...)` 模式。

## 3. 架构与约定
- **统一门面**：全项目仅依赖 SLF4J，不直接绑定具体实现，便于由 Spring Boot 自动装配 Logback。
- **包级分级**：在 `application.yml` 中将 `com.mcpgateway` 与 `org.springframework.ai.mcp` 设为 `DEBUG`，其余包保持 Spring Boot 默认级别（INFO），属于“按包名调低”而非按类精细控制。
- **无全局 AOP/拦截器**：未发现基于 `@Slf4j`、AOP 切面或 WebFilter 的统一请求日志收集；日志主要散落在业务组件内部（集群同步、Redis 会话注册等）。
- **结构化字段**：日志输出为字符串模板拼接（如 `log.info("Received cluster sync: action={}, toolId={}, ...", ...)`），未采用 JSON 结构化日志库，也未定义统一的 MDC/TraceId 注入逻辑。
- **Sink 与输出**：完全依赖 Logback 默认控制台输出，未配置文件滚动、异步 Appender 或外部日志采集（Filebeat/Fluentd/Loki 等）。

## 4. 开发者应遵循的规则
- **统一 API**：使用 `org.slf4j.Logger` + `LoggerFactory.getLogger(ClassName.class)` 获取 logger，避免直接使用 `System.out`/`printStackTrace`。
- **级别选择**：错误/异常用 `error`，可恢复问题用 `warn`，关键流程节点用 `info`，调试信息用 `debug`；不要滥用 `debug` 输出大量对象。
- **包级开关**：通过修改 `application.yml` 中 `logging.level.com.mcpgateway` 控制应用日志粒度，必要时对子包单独覆盖。
- **暂不强制结构化**：当前以字符串模板为主，如需接入集中式日志平台，建议后续引入 JSON 编码器并在 `logback-spring.xml` 中统一配置。
- **注意敏感信息**：当前未见脱敏策略，记录参数时避免打印密码、密钥等敏感字段。