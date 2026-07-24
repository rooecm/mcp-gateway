# MCP协议网关核心

<cite>
**本文引用的文件**   
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [application.yml](file://src/main/resources/application.yml)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能考虑](#性能考虑)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本文件聚焦于MCP协议网关的核心模块，系统性阐述请求处理流程、路由机制与负载均衡策略。文档围绕以下关键职责展开：
- McpController如何接收并分发MCP协议请求
- ToolExecutionHandler如何协调工具执行与结果聚合
- McpToolRegistrationService如何管理工具注册与发现
- 与上游MCP服务的通信机制及协议转换过程
- 错误处理策略、可观测性与调试技巧
- 面向初学者的MCP协议基础概念与面向资深开发者的实现细节

## 项目结构
MCP协议网关采用分层与按功能域组织相结合的结构。与MCP协议网关核心密切相关的代码位于mcp与gateway子包中，同时通过security、config等横切能力提供安全、弹性与配置支撑。

```mermaid
graph TB
subgraph "入口与安全"
C["McpController"]
F["ApiKeyAuthWebFilter"]
E["GlobalExceptionHandler"]
end
subgraph "工具编排"
R["McpToolRegistrationService"]
H["ToolExecutionHandler"]
TH["HttpToolHandler"]
TN["McpNativeToolHandler"]
I["ToolHandler(接口)"]
DSP["DatabaseToolSpecificationProvider"]
end
subgraph "上游通信"
U["McpUpstreamClient"]
B["BackendHttpClient"]
end
subgraph "策略与弹性"
S["ReactiveSecurityPolicyEvaluator"]
RL["RedisRateLimitPolicy"]
TW["TimeWindowPolicy"]
IP["IpWhitelistPolicy"]
RC["ResilienceConfig"]
end
subgraph "持久化"
LOG["ToolInvocationLogRepository"]
end
C --> R
C --> H
H --> TH
H --> TN
TH --> U
TN --> U
U --> B
C --> S
S --> RL
S --> TW
S --> IP
H --> LOG
C --> E
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [application.yml](file://src/main/resources/application.yml)

## 核心组件
- McpController：作为MCP协议请求的入口，负责鉴权、策略评估、参数校验、路由到具体工具处理器，以及统一异常处理。
- ToolExecutionHandler：编排工具执行生命周期，包括上下文构建、策略检查、调用具体ToolHandler、记录日志与返回标准化结果。
- McpToolRegistrationService：维护工具元数据与注册表，支持动态发现与更新，为路由与描述生成提供依据。
- ToolHandler家族：抽象工具执行接口，HttpToolHandler用于HTTP型工具，McpNativeToolHandler用于原生MCP工具。
- McpUpstreamClient与BackendHttpClient：封装与上游MCP服务或后端HTTP服务的通信，承载重试、熔断、超时等弹性能力。
- 安全与策略：ApiKey鉴权过滤器与策略评估器（限流、时间窗、IP白名单）在请求进入时进行拦截与决策。
- 可观测性：工具调用日志持久化，便于审计与排障。

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

## 架构总览
下图展示了从客户端发起MCP请求到工具执行与上游调用的端到端流程，包含鉴权、策略评估、路由、执行与回写日志的关键路径。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Controller as "McpController"
participant Policy as "ReactiveSecurityPolicyEvaluator"
participant Reg as "McpToolRegistrationService"
participant Exec as "ToolExecutionHandler"
participant Handler as "ToolHandler(实现)"
participant Upstream as "McpUpstreamClient/BackendHttpClient"
participant LogRepo as "ToolInvocationLogRepository"
Client->>Filter : "携带API Key的请求"
Filter-->>Controller : "鉴权通过后放行"
Controller->>Policy : "策略评估(限流/时间窗/IP白名单)"
Policy-->>Controller : "评估结果"
Controller->>Reg : "解析目标工具元数据"
Reg-->>Controller : "工具定义/路由信息"
Controller->>Exec : "委托执行"
Exec->>Handler : "选择具体处理器(HTTP/原生MCP)"
Handler->>Upstream : "转发至上游MCP/后端HTTP"
Upstream-->>Handler : "响应数据"
Handler-->>Exec : "标准化结果"
Exec->>LogRepo : "写入调用日志"
Exec-->>Controller : "返回结果"
Controller-->>Client : "MCP协议响应"
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

## 详细组件分析

### McpController：请求接入与路由
- 职责
  - 接收MCP协议请求，提取上下文（如API Key、租户、工具名、参数）。
  - 触发安全策略评估（限流、时间窗、IP白名单）。
  - 基于工具名称与集合信息完成路由，委托给执行器。
  - 统一异常映射与响应格式化。
- 关键点
  - 与鉴权过滤器协作，确保仅合法请求进入业务层。
  - 与注册服务交互获取工具元数据，驱动后续路由与参数校验。
  - 将执行结果转换为MCP协议期望的响应格式。

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### ToolExecutionHandler：执行编排与结果聚合
- 职责
  - 构建执行上下文（工具ID、参数、调用者、策略上下文）。
  - 选择并调用具体ToolHandler实现。
  - 捕获异常、记录日志、返回标准化结果。
- 关键点
  - 对HTTP与原生MCP两类工具提供一致的执行语义。
  - 与注册服务联动，保证工具定义与执行一致性。
  - 与弹性配置集成，支持重试、熔断、超时控制。

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

#### 执行流程图
```mermaid
flowchart TD
Start(["进入执行"]) --> BuildCtx["构建执行上下文"]
BuildCtx --> SelectHandler{"选择处理器"}
SelectHandler --> |HTTP| CallHttp["调用HttpToolHandler"]
SelectHandler --> |原生MCP| CallNative["调用McpNativeToolHandler"]
CallHttp --> UpstreamCall["通过McpUpstreamClient/BackendHttpClient访问上游"]
CallNative --> UpstreamCall
UpstreamCall --> Normalize["标准化结果"]
Normalize --> Log["写入调用日志"]
Log --> Return(["返回结果"])
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

### McpToolRegistrationService：工具注册与发现
- 职责
  - 维护工具清单与版本信息，支持动态注册与更新。
  - 提供工具元数据查询，供控制器与执行器使用。
  - 与数据库规范提供者协作，补充工具能力描述。
- 关键点
  - 与数据库工具规范提供者结合，自动发现与生成工具定义。
  - 提供缓存或内存索引以提升查询性能。

章节来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)

### 工具处理器族：ToolHandler及其实现
- 设计要点
  - ToolHandler定义统一的执行接口，屏蔽底层差异。
  - HttpToolHandler负责HTTP型工具的参数组装、鉴权头注入、响应解析。
  - McpNativeToolHandler负责原生MCP协议的编解码与消息转发。
- 扩展性
  - 新增工具类型只需实现ToolHandler并在注册中心登记即可。

章节来源
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)

### 与上游MCP服务的通信机制
- 角色分工
  - McpUpstreamClient：面向上游MCP服务的专用客户端，负责会话、消息编解码与路由。
  - BackendHttpClient：通用HTTP客户端，用于非MCP的后端服务调用。
- 弹性特性
  - 通过ResilienceConfig集中配置重试、熔断、超时与降级策略。
- 负载均衡
  - 当存在多个上游实例时，可在客户端层实现轮询、加权或基于健康状态的挑选策略。

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

## 依赖关系分析
- 组件耦合
  - McpController依赖注册服务与策略评估器，低耦合地委派执行。
  - ToolExecutionHandler依赖具体ToolHandler实现，遵循开闭原则。
  - 上游通信通过独立客户端抽象，便于替换与测试。
- 外部依赖
  - 安全策略依赖Redis（限流）、时间窗与IP白名单策略。
  - 日志依赖持久化仓库。

```mermaid
classDiagram
class McpController {
+处理请求()
+路由()
+异常处理()
}
class ToolExecutionHandler {
+编排执行()
+选择处理器()
+记录日志()
}
class McpToolRegistrationService {
+注册工具()
+查询工具()
+同步元数据()
}
class ToolHandler {
<<interface>>
+执行()
}
class HttpToolHandler {
+执行()
}
class McpNativeToolHandler {
+执行()
}
class McpUpstreamClient {
+发送MCP消息()
+解析响应()
}
class BackendHttpClient {
+发送HTTP请求()
+解析响应()
}
class ReactiveSecurityPolicyEvaluator {
+评估策略()
}
class RedisRateLimitPolicy
class TimeWindowPolicy
class IpWhitelistPolicy
class ResilienceConfig
class ToolInvocationLogRepository
McpController --> McpToolRegistrationService : "查询工具"
McpController --> ReactiveSecurityPolicyEvaluator : "策略评估"
McpController --> ToolExecutionHandler : "委托执行"
ToolExecutionHandler --> ToolHandler : "调用实现"
ToolExecutionHandler --> ToolInvocationLogRepository : "记录日志"
ToolHandler <|-- HttpToolHandler
ToolHandler <|-- McpNativeToolHandler
HttpToolHandler --> McpUpstreamClient : "可能使用"
McpNativeToolHandler --> McpUpstreamClient : "使用"
McpUpstreamClient --> BackendHttpClient : "复用HTTP能力"
ReactiveSecurityPolicyEvaluator --> RedisRateLimitPolicy
ReactiveSecurityPolicyEvaluator --> TimeWindowPolicy
ReactiveSecurityPolicyEvaluator --> IpWhitelistPolicy
ResilienceConfig ..> McpUpstreamClient : "配置弹性"
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

## 性能考虑
- 连接与并发
  - 合理设置HTTP客户端连接池大小与最大并发数，避免上游拥塞。
  - 针对长耗时工具启用异步执行与背压控制。
- 缓存与去重
  - 对只读工具结果引入短期缓存；对幂等请求做请求去重。
- 弹性与降级
  - 利用ResilienceConfig配置合理的重试次数、退避策略与熔断阈值。
  - 对上游不可用场景提供快速失败与降级响应。
- 资源隔离
  - 对不同租户或工具集划分线程池或信号量，防止雪崩。
- 监控与指标
  - 暴露关键指标（QPS、延迟分布、错误率、熔断状态），配合告警。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见问题定位
  - 鉴权失败：检查API Key是否正确、过滤器是否生效。
  - 策略拒绝：查看限流、时间窗、IP白名单策略命中情况。
  - 上游不可用：确认McpUpstreamClient/BackendHttpClient连通性与弹性配置。
  - 工具未注册：核对McpToolRegistrationService中的工具清单与版本。
- 日志与追踪
  - 通过ToolInvocationLogRepository检索调用链路，定位失败点。
  - 结合全局异常处理器输出结构化错误信息。
- 调试建议
  - 开启调试日志级别，关注关键节点耗时。
  - 使用最小复现用例逐步缩小问题范围。

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 结论
MCP协议网关以清晰的层次与职责分离实现了高内聚、低耦合的工具编排与协议转换。通过注册服务、执行器与上游客户端的解耦设计，系统具备良好的可扩展性与弹性能力。配合完善的安全策略与可观测性，能够在复杂生产环境中稳定运行。

[本节为总结性内容，不直接分析具体文件]

## 附录

### MCP协议基础概念（面向初学者）
- 什么是MCP：一种用于模型与工具之间交互的协议，强调工具发现、调用与结果交换。
- 核心要素
  - 工具定义：描述工具名称、参数、返回值与能力说明。
  - 工具调用：客户端根据工具定义构造请求并发送到网关。
  - 结果返回：网关将上游响应转换为MCP协议格式返回给客户端。
- 典型流程
  - 客户端发现工具 -> 构造调用请求 -> 网关鉴权与策略评估 -> 路由到具体工具 -> 转发到上游 -> 返回结果。

[本节为概念性介绍，不直接分析具体文件]

### 请求处理流程示例（以路径引用代替代码片段）
- 鉴权与策略评估
  - 参考：[ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)、[ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- 路由与执行
  - 参考：[McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)、[ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- 工具处理器选择
  - 参考：[ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)、[HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)、[McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- 上游通信与弹性
  - 参考：[McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)、[BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)、[ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- 日志与异常
  - 参考：[ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)、[GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

[本节为流程指引，不直接分析具体文件]
