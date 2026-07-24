# MCP Gateway 解耦 Spring AI / MCP SDK 实施计划

## 背景与核心结论

- 源码中 `org.springframework.ai.*` import = 0。实际依赖的是 MCP 官方独立 SDK `io.modelcontextprotocol.sdk:0.17.0`（由 spring-ai-starter 传递引入）+ Spring AI 自动装配 `McpServerAutoConfiguration`。
- SDK 使用仅集中在 **mcp-registry** 和 **mcp-runtime** 两个模块的 7 个源文件。其余 6 模块零 SDK 引用。
- 已有领域防腐基础：`mcp-storage/src/main/java/com/mcpgateway/common/port/ToolRegistrationPort.java` 已是面向业务的端口，`McpToolRegistrationService implements ToolRegistrationPort`，业务层（mcp-admin）已与 SDK 隔离。解耦只需聚焦 mcp-registry / mcp-runtime 内部。
- 目标：引入端口适配器 + 防腐层，让业务代码零 SDK import，SDK 退化为可替换适配器；保留协议引擎合规性。

## 核心策略

依赖倒置 + 端口适配器 + 防腐层。设计纪律：
1. **端口面向业务语义**——暴露 `ToolDefinition` 而非 `AsyncToolSpecification`，否则防腐层名存实亡。
2. **SDK 类型转换集中到 `adapter` 子包**——业务代码 grep 不到 `io.modelcontextprotocol`。
3. **字段级映射零拷贝**——record→record 直接构造，禁止 JSON 序列化往返（热路径性能约束）。
4. **直接透传 Flux**——Session 端口的 `responseStream` 不额外包 `Flux.create`，避免背压/取消语义被破坏。
5. **端口方法全返回 Mono/Flux**——禁止 `block()`（仅启动期 `DatabaseToolSpecificationProvider` 例外）。

## 模块与包布局

| 类别 | 位置 |
|------|------|
| 领域 DTO | `mcp-common/src/main/java/com/mcpgateway/common/protocol/` |
| 端口接口 | `mcp-storage/src/main/java/com/mcpgateway/common/port/`（与现有 ToolRegistrationPort 同处） |
| 工具适配器 | `mcp-registry/src/main/java/com/mcpgateway/tool/adapter/` |
| Session 适配器 | `mcp-runtime/src/main/java/com/mcpgateway/session/adapter/` |
| Server bootstrap | `mcp-gateway-app/src/main/java/com/mcpgateway/config/` |

> 端口放 mcp-storage（与 ToolRegistrationPort 一致）；DTO 放 mcp-common（最基础、所有模块可见，且 mcp-adapter 的 handler 也需要）。

---

## 阶段 0：清理冗余依赖（P0 · 零风险 · 立即）

**改动**：
- `mcp-adapter/pom.xml`：删除 L23-26 的 `spring-ai-starter-mcp-server-webflux`（源码零 SDK import，纯冗余）。
- `mcp-runtime/pom.xml`：删除重复声明（mcp-runtime 通过 mcp-registry 传递已获得 SDK 依赖）。

**验证**：`mvn compile -pl mcp-adapter,mcp-runtime -am`
**回滚**：恢复 4 行 pom 声明
**测试影响**：零

---

## 阶段 1：工具注册端口解耦（P1 · 高收益 · 低风险 · 核心）

> 这是投入产出比最高的切入点。`McpToolRegistrationService` 与 `DatabaseToolSpecificationProvider` **无单元测试覆盖**，解耦对现有测试零影响。

### 1.1 新增领域 DTO（mcp-common/common/protocol/）

```java
public record ToolDefinition(String name, String description, String inputSchemaJson) {}

public record ToolCallRequest(String toolName, Map<String, Object> arguments, String apiKey) {}

public record ToolCallResult(String content, boolean isError) {
    public static ToolCallResult success(String data) { return new ToolCallResult(data != null ? data : "{}", false); }
    public static ToolCallResult error(String message) { return new ToolCallResult(message, true); }
}

/** 启动期工具注册载体（替代 List<AsyncToolSpecification> Bean） */
public record ToolRegistration(ToolDefinition definition, ToolCallHandler handler) {}
```

### 1.2 新增 ToolServerPort（mcp-storage/common/port/）

```java
public interface ToolServerPort {
    Mono<Void> addTool(ToolDefinition definition, ToolCallHandler handler);
    Mono<Void> removeTool(String toolName);
    Mono<Void> notifyToolsListChanged();

    @FunctionalInterface
    interface ToolCallHandler {
        Mono<ToolCallResult> handle(ToolCallRequest request);
    }
}
```

> 区分两个端口：`ToolRegistrationPort`（已有，集群感知的业务面）vs `ToolServerPort`（新增，向 MCP Server 引擎增删工具的基础设施面）。`McpToolRegistrationService implements ToolRegistrationPort` 并内部依赖 `ToolServerPort`。

### 1.3 新增 SdkToolServerAdapter + 配置（mcp-registry/tool/adapter/）

```java
public class SdkToolServerAdapter implements ToolServerPort {
    private final McpAsyncServer server;
    public SdkToolServerAdapter(@Lazy McpAsyncServer server) { this.server = server; }

    @Override
    public Mono<Void> addTool(ToolDefinition def, ToolCallHandler handler) {
        McpSchema.Tool mcpTool = McpSchema.Tool.builder()
            .name(def.name()).description(def.description())
            .inputSchema(McpJsonMapper.getDefault(), def.inputSchemaJson()).build();
        BiFunction<McpAsyncServerExchange, McpSchema.CallToolRequest, Mono<McpSchema.CallToolResult>> sdkHandler =
            (exchange, req) -> {
                String apiKey = extractApiKey(exchange);           // 字段提取
                Map<String,Object> args = req.arguments() != null ? req.arguments() : Map.of();
                return handler.handle(new ToolCallRequest(def.name(), args, apiKey))
                    .map(r -> new McpSchema.CallToolResult(r.content(), r.isError())); // 字段级映射零拷贝
            };
        McpServerFeatures.AsyncToolSpecification spec =
            McpServerFeatures.AsyncToolSpecification.builder().tool(mcpTool).callHandler(sdkHandler).build();
        return server.addTool(spec).then(server.notifyToolsListChanged());
    }
    // removeTool / notifyToolsListChanged 直接委托
}
```
配套 `SdkToolServerConfig` 提供 `@Bean ToolServerPort`。

### 1.4 新增 ToolCallHandlerFactory（mcp-registry/tool/）

> **消除重复代码**——当前 `McpToolRegistrationService.buildCallHandler()`(L240-277) 与 `DatabaseToolSpecificationProvider`(L124-156) 的 handler 逻辑几乎逐字重复，`toCallToolResult()` 也复制了两份。提取共享工厂：

```java
@Component
public class ToolCallHandlerFactory {
    private final ToolExecutionHandler executionHandler;
    private final ApiKeyReactiveAuthenticationManager authManager;
    public ToolCallHandler create(Tool tool) {
        return (ToolCallRequest req) -> {
            if (req.apiKey() == null || req.apiKey().isBlank())
                return Mono.just(ToolCallResult.error("Missing or invalid API key"));
            return authManager.authenticate(req.apiKey())
                .flatMap(ctx -> executionHandler.execute(tool, req.arguments(), ctx))
                .map(r -> r.isSuccess() ? ToolCallResult.success(r.getData()) : ToolCallResult.error(r.getError()))
                .onErrorResume(e -> Mono.just(ToolCallResult.error("Internal error: " + e.getMessage())));
        };
    }
}
```

### 1.5 新增 SdkToolSpecificationConverter（mcp-registry/tool/adapter/）

> 阶段 2 替换 auto-config 前，`McpServerAutoConfiguration` 仍需消费 `List<AsyncToolSpecification>` Bean。此 `@Configuration` 消费 `List<ToolRegistration>`（领域）并转换为 `List<AsyncToolSpecification>`（SDK），把 SDK 类型构造收口于此。阶段 2 后可移除。

### 1.6 重构现有文件

| 文件 | 改动 |
|------|------|
| `McpToolRegistrationService.java` | 字段 `McpAsyncServer`(L44)→`ToolServerPort`+`ToolCallHandlerFactory`；构造器移除 `@Lazy McpAsyncServer`(L62)；删除 `buildMcpTool`/`buildCallHandler`/`toCallToolResult`；`registerToolLocally` 改调 `toolServerPort.addTool(def, handlerFactory.create(tool))`；**移除全部 io.modelcontextprotocol import** |
| `DatabaseToolSpecificationProvider.java` | `@Bean` 返回 `List<ToolRegistration>`(原 L56-58 返回 `List<AsyncToolSpecification>`)；删除重复 handler 与 `toCallToolResult`；改用 `ToolDefinitionBuilder` + `handlerFactory`；**移除全部 SDK import** |

**验证**：`mvn test -pl mcp-registry,mcp-runtime -am`
**回滚**：`git revert`（单次提交）
**测试影响**：零
**收益**：`McpToolRegistrationService` 的 SDK import 从 5 降为 0；消除两处重复 call handler；grep `io.modelcontextprotocol` 在 mcp-registry 业务代码中归零（仅剩 adapter 子包）

---

## 阶段 2：替换 Spring AI auto-config（P2 · 中收益 · 中风险）

> 前置：阶段 1 完成。目标：移除 spring-ai-starter，直接依赖 io.modelcontextprotocol.sdk，"甩掉 Spring AI"。

### 2.1 新增 McpServerBootstrap（mcp-gateway-app/config/）
手动构建 `McpAsyncServer` Bean：消费 `RedisSharedTransportProvider` + `List<ToolRegistration>`（经 converter 转 specs）+ 配置属性（server name/version/capabilities）。保留 `@Lazy` 与 `setSessionFactory` 回调时机（与 SDK auto-config 行为对齐）。

### 2.2 改 pom 与 yml
- `mcp-registry/pom.xml`：`spring-ai-starter-mcp-server-webflux` → `io.modelcontextprotocol.sdk:mcp:0.17.0`
- `mcp-gateway-app`/根 pom：可选移除 `spring-ai-bom`
- `application.yml`：移除 `spring.ai.mcp.server.*`(L15-26)、`autoconfigure.exclude` 中的 `McpServerStreamableHttpWebFluxAutoConfiguration`(L11-13)、`logging.level.org.springframework.ai.mcp`(L88)

**风险（关键）**：`McpAsyncServer.builder()` 的确切 API（方法名/参数）基于推断。**实施前必须反编译或用 IDE 查看本地仓库的 `McpServerAutoConfiguration` 源码，1:1 复制其构造链**，避免遗漏默认值（protocolVersions、objectMapper 配置、toolChangeNotification 等）。

**验证**：`mvn compile` + `mvn test` + 手动启动验证 MCP 端点（initialize / tools/list / tools/call / Session 跨节点可见性）
**回滚**：恢复 pom + yml + 删 bootstrap
**收益**：移除 Spring AI starter 依赖，保留 MCP 官方 SDK 引擎

---

## 阶段 3：Session / Transport 端口（P3 · 暂缓评估）

> 前置：阶段 1-2 稳定运行后，**仅当确有更换 SDK 版本或自研引擎需求时**再推进。

### 3.1 新增
- `McpSessionPort`（mcp-storage/common/port/）：封装 `McpStreamableServerSession` 的 accept/responseStream/replay/listeningStream/sendNotification/delete/closeGracefully，嵌套 `SseSink` 接口解耦 FluxSink
- `SdkSessionAdapter`（mcp-runtime/session/adapter/）：包装 SDK session
- `JsonRpcMessage`/`JsonRpcRequest`/`JsonRpcResponse`/`JsonRpcNotification` + `JsonRpcCodec`（mcp-common/common/protocol/）：替代 `McpSchema.*` 与 `deserializeJsonRpcMessage`
- `InitializeRequest`/`InitializeResult` DTO

### 3.2 重构
- `RedisSharedSessionManager`：`findSession` 返回 `Optional<McpSessionPort>`；`Factory`→`SessionFactoryPort`；ConcurrentHashMap 与 Redis TTL 逻辑不变
- `McpTransportRequestProcessor`：`McpSchema.deserializeJsonRpcMessage`→`JsonRpcCodec.deserialize`；session 类型→`McpSessionPort`
- `McpController`：`McpTransportContext`→`Map<String,Object>`；`McpError`→简单 record；`HttpHeaders.MCP_SESSION_ID`→字符串常量
- `SseSessionTransport`→`SseTransportAdapter implements McpSessionPort.SseSink`

### 3.3 不做的事
- **不给 `RedisSharedTransportProvider` 加独立端口**——它已 implements SDK 接口，本质就是适配器，再加端口是冗余包装。阶段 2 的 bootstrap 直接使用它即可。

**测试影响**：高——`McpTransportRequestProcessorTest`、`RedisSharedSessionManagerTest`、`RedisSharedTransportProviderTest` 等 4 个测试文件 mock SDK 类型需重写
**性能约束**：`responseStream` 直接透传 SDK 的 Flux，仅在 `.map()` 做事件转换；不引入 `Flux.defer`/额外 `Flux.create`；不引入背压操作符

---

## 阶段 4：自研协议引擎（P4 · 远期 · 暂不规划）

彻底移除 `io.modelcontextprotocol.sdk`，用自研实现替换 SdkToolServerAdapter / SdkSessionAdapter。高成本高风险（需重写 JSON-RPC 分发、replay event-id 存储、SSE 背压），仅在需完全脱离 SDK 生态时投入。阶段 1-3 的端口已为此留下干净接缝。

---

## 依赖关系

```
阶段 0 (清理 pom) ───────────────────────── 无依赖，立即
阶段 1 (工具注册端口) ───────────────────── 无依赖，立即（与阶段 0 可并行）
    │
    └── 阶段 2 (替换 auto-config) ────────── 依赖阶段 1
              │
              └── 阶段 3 (Session/Transport 端口) ── 依赖阶段 1（建议阶段 2 稳定后）
                       │
                       └── 阶段 4 (自研引擎) ── 依赖阶段 3
```

**推荐执行顺序**：阶段 0 → 阶段 1 → 阶段 2 →（评估）阶段 3 →（远期）阶段 4

---

## 风险与缓解

| 风险 | 缓解 |
|------|------|
| 阶段 2 `McpAsyncServer.builder()` API 不确定 | 实施前反编译/查看 `McpServerAutoConfiguration` 源码，1:1 复制构造链；启动后对比日志中 Server capabilities 输出 |
| `@Lazy` 循环依赖被破坏 | `SdkToolServerAdapter` 构造器保留 `@Lazy McpAsyncServer`（与原代码 L62 一致）；阶段 2 手动配置可控制初始化顺序 |
| `McpAsyncServerExchange.transportContext()` 的 apiKey 提取语义偏差 | `SdkToolServerAdapter` 的 handler 包装严格复制原 `buildCallHandler`(L242-276) 的 context 提取逻辑；新增 adapter 单测验证 apiKey 透传 |
| 阶段 3 JSON-RPC 映射不完整 | 替换 `deserializeJsonRpcMessage` 前，先写参数化测试验证 `JsonRpcCodec.deserialize` 对 initialize/tools-list/notification/response 的输出与 SDK 完全一致 |
| 阶段 3 SSE 流背压/取消语义破坏 | `responseStream` 直接透传 SDK Flux，保持现有 `Flux.create(sink -> {... sink.onCancel(...)})` 结构不变；集成测试验证客户端断连后 handler 不再执行 |
| 阶段 3 测试大规模回归 | 采用"双实现并存"：保留旧测试（mock SDK，验证 adapter），新增测试（mock 端口，验证业务），逐步迁移 |
| 集群 Session 共享行为变更 | 阶段 1 不触碰 Session 层，集群行为零变更；阶段 3 保持 `SessionEntry` 结构与 `REDIS_RENEWAL_INTERVAL` 逻辑不变 |

---

## 拒绝的替代方案

1. **全盘重写自研协议引擎**：风险高、ROI 低，协议合规性回归风险大（replay/listeningStream 边界细节多）。改为渐进端口适配，保留 SDK 引擎作为可替换实现。
2. **给 RedisSharedTransportProvider 加独立端口**：它已 implements SDK 接口即适配器，再加自己的端口是冗余包装，徒增接口数。
3. **端口照搬 SDK API（暴露 AsyncToolSpecification）**：SDK 形状会顺着端口泄漏回业务，防腐层名存实亡。端口必须面向业务语义（ToolDefinition）。
4. **一步到位全 6 层重写**：大爆炸式改动静默风险高、难回滚。改为分阶段，每阶段独立编译/测试/回滚。

---

## 关键文件（按重要性）

1. `mcp-registry/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java` — 阶段 1 核心，SDK 耦合最深的业务类（L44 字段、L62 注入、L108/132/109/133 调用、L240-277 handler）
2. `mcp-registry/src/main/java/com/mcpgateway/tool/DatabaseToolSpecificationProvider.java` — 阶段 1 第二目标（L56-58 Bean 类型、L124-156 重复 handler）
3. `mcp-runtime/src/main/java/com/mcpgateway/transport/McpTransportRequestProcessor.java` — 阶段 3 热路径核心（L53 反序列化、L85 responseStream、L125 replay、L131 listeningStream）
4. `mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java` — 阶段 3 Session 边界（L34 Factory、L65 findSession）
5. `mcp-gateway-app/src/main/resources/application.yml` — 阶段 2 配置迁移目标（L11-13 exclude、L15-26 server 配置、L88 logging）

---

## 文档落地（执行准备）

将本计划作为设计文档保存至代码仓库，供后续分阶段执行参考：

- **保存位置**：`d:\mcp-gateway\docs\MCP_SDK_解耦实施计划.md`
- **内容**：本计划全文（背景、策略、阶段 0-4、依赖关系、风险、拒绝方案、关键文件）
- **与现有文档关系**：与 `docs/MCP_Gateway_系统实现方案.md` 并列——前者记录解耦架构决策与实施路径，后者记录系统整体实现方案
- **后续执行**：按「推荐执行顺序」阶段 0 → 1 → 2 →（评估）3 →（远期）4 逐步实施，每阶段独立提交、独立验证、可独立回滚
- **执行方式**：当前仅落地文档，不改动任何源码；后续启动各阶段时再派 Coding 子代理按本计划实施
