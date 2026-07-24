# MCP协议配置

<cite>
**本文引用的文件**   
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)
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
本文件面向MCP Gateway的MCP协议配置，覆盖上游MCP服务连接、协议版本与消息格式转换、工具注册与动态发现、生命周期管理、客户端连接池与超时重试、协议扩展点（自定义转换器与拦截器）、调试与日志、监控指标、安全与访问控制、流量控制等关键主题。文档以代码仓库中的实际实现为依据，提供可操作的配置要点与最佳实践建议。

## 项目结构
MCP Gateway采用分层与模块化组织：
- 入口与启动类负责应用初始化与自动装配
- 配置层集中管理HTTP/响应式客户端、安全、弹性策略、集群传输与监控
- 网关层封装上游MCP客户端与后端HTTP调用
- MCP协议层暴露控制器、工具执行处理器、工具注册与定义构建器、协议转换器
- 安全层提供认证过滤器、策略评估器与限流策略
- 集群层基于Redis提供会话注册、共享传输与工具同步

```mermaid
graph TB
subgraph "应用入口"
App["McpGatewayApplication"]
end
subgraph "配置层"
C1["WebClientConfig"]
C2["ResilienceConfig"]
C3["SecurityConfig"]
C4["ActuatorConfig"]
C5["ClusterTransportConfig"]
end
subgraph "MCP协议层"
M1["McpController"]
M2["ToolExecutionHandler"]
M3["McpToolRegistrationService"]
M4["OpenApiToToolConverter"]
M5["ToolDefinitionBuilder"]
H1["HttpToolHandler"]
H2["McpNativeToolHandler"]
end
subgraph "网关层"
G1["BackendHttpClient"]
G2["McpUpstreamClient"]
end
subgraph "安全层"
S1["ApiKeyAuthWebFilter"]
S2["ReactiveSecurityPolicyEvaluator"]
S3["RedisRateLimitPolicy"]
S4["IpWhitelistPolicy"]
S5["TimeWindowPolicy"]
S6["ApiKeyReactiveAuthenticationManager"]
end
subgraph "集群层"
CL1["RedisSessionRegistry"]
CL2["RedisSharedTransportProvider"]
CL3["ClusterToolSyncPublisher"]
CL4["ClusterToolSyncListener"]
end
App --> C1
App --> C2
App --> C3
App --> C4
App --> C5
M1 --> M2
M1 --> M3
M2 --> H1
M2 --> H2
M3 --> M4
M3 --> M5
M2 --> G1
M2 --> G2
S1 --> S2
S2 --> S3
S2 --> S4
S2 --> S5
S1 --> S6
CL1 --> CL2
CL3 --> CL4
```

图表来源
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)

章节来源
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

## 核心组件
- 协议接入与控制面
  - McpController：对外暴露MCP协议端点，统一路由到工具执行处理器
  - ToolExecutionHandler：编排工具执行流程，协调具体处理器与上游调用
  - McpToolRegistrationService：负责工具注册、动态发现与生命周期管理
  - OpenApiToToolConverter / ToolDefinitionBuilder：将外部定义转换为MCP工具描述
- 上游通信
  - BackendHttpClient：对后端HTTP服务的响应式调用封装
  - McpUpstreamClient：对上游MCP服务的连接与消息交互封装
- 安全与策略
  - ApiKeyAuthWebFilter：API Key鉴权过滤器
  - ReactiveSecurityPolicyEvaluator：策略评估编排器
  - RedisRateLimitPolicy / IpWhitelistPolicy / TimeWindowPolicy：限流、白名单、时间窗口策略
  - ApiKeyReactiveAuthenticationManager：API Key认证管理器
- 集群与共享传输
  - RedisSessionRegistry：基于Redis的会话注册表
  - RedisSharedTransportProvider：共享传输提供者
  - ClusterToolSyncPublisher / ClusterToolSyncListener：工具同步发布与监听
- 配置与可观测性
  - WebClientConfig：响应式HTTP客户端配置（连接池、超时）
  - ResilienceConfig：弹性策略（重试、熔断、退避）
  - SecurityConfig：安全相关配置
  - ActuatorConfig：监控与健康检查
  - ClusterTransportConfig：集群传输配置

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)

## 架构总览
下图展示了从请求进入、鉴权与策略评估、工具解析与执行、到上游MCP/HTTP调用的整体流程，以及集群层面的工具同步机制。

```mermaid
sequenceDiagram
participant Client as "MCP客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Evaluator as "ReactiveSecurityPolicyEvaluator"
participant Controller as "McpController"
participant Exec as "ToolExecutionHandler"
participant Reg as "McpToolRegistrationService"
participant Conv as "OpenApiToToolConverter"
participant Builder as "ToolDefinitionBuilder"
participant Upstream as "McpUpstreamClient"
participant Http as "BackendHttpClient"
participant Redis as "Redis(会话/限流)"
Client->>Filter : "携带API Key的请求"
Filter->>Evaluator : "鉴权与策略评估"
Evaluator->>Redis : "读取限流/白名单/时间窗口状态"
Evaluator-->>Filter : "评估结果"
Filter-->>Controller : "通过则放行"
Controller->>Reg : "解析/获取工具定义"
Reg->>Conv : "必要时进行OpenAPI转换"
Conv-->>Reg : "标准化工具描述"
Reg->>Builder : "构建最终工具定义"
Builder-->>Reg : "返回工具定义"
Controller->>Exec : "分发到执行处理器"
Exec->>Upstream : "调用上游MCP服务"
Exec->>Http : "或调用后端HTTP工具"
Upstream-->>Exec : "返回结果"
Http-->>Exec : "返回结果"
Exec-->>Controller : "聚合结果"
Controller-->>Client : "返回MCP响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

## 详细组件分析

### 上游MCP服务连接配置
- 连接与消息交互由McpUpstreamClient负责，通常基于响应式HTTP/WebSocket通道与上游MCP服务通信
- 连接参数（如目标地址、协议版本协商、TLS、证书、代理等）应通过配置中心或配置文件注入
- 连接复用与池化可通过底层WebClient配置进行统一管理，避免频繁握手开销
- 建议为不同上游实例设置独立命名空间或标签，便于健康检查与故障隔离

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)

### 协议版本兼容性与消息格式转换
- 协议版本兼容性由McpController与McpUpstreamClient在握手阶段协商，确保下游客户端与上游服务之间的最小公共能力集
- 消息格式转换由OpenApiToToolConverter与ToolDefinitionBuilder完成，将外部工具定义（如OpenAPI）转换为MCP内部工具模型
- 建议在入口处记录并校验协议版本号，不兼容时快速失败并返回明确错误码

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)

### 工具注册机制、动态发现与生命周期管理
- McpToolRegistrationService负责工具的注册、更新与销毁，支持热加载与动态发现
- 工具定义来源包括本地配置、数据库、OpenAPI导入等；转换后由ToolDefinitionBuilder生成标准工具描述
- 生命周期事件（创建、更新、删除）可通过集群层发布/订阅机制广播至其他节点，保证一致性

```mermaid
classDiagram
class McpToolRegistrationService {
+注册工具()
+更新工具()
+移除工具()
+列出工具()
}
class OpenApiToToolConverter {
+转换()
}
class ToolDefinitionBuilder {
+构建()
}
class ClusterToolSyncPublisher {
+发布同步事件()
}
class ClusterToolSyncListener {
+监听同步事件()
}
McpToolRegistrationService --> OpenApiToToolConverter : "使用"
McpToolRegistrationService --> ToolDefinitionBuilder : "使用"
McpToolRegistrationService --> ClusterToolSyncPublisher : "触发"
ClusterToolSyncPublisher --> ClusterToolSyncListener : "广播"
```

图表来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)

章节来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)

### MCP客户端连接池、超时与重试策略
- 连接池与超时：通过WebClientConfig统一配置连接池大小、最大空闲连接、连接超时、读写超时等
- 重试与熔断：通过ResilienceConfig配置重试次数、退避策略、熔断阈值与恢复窗口
- 针对上游MCP与后端HTTP分别设置差异化策略，避免级联故障

```mermaid
flowchart TD
Start(["请求进入"]) --> PoolCheck["检查连接池可用性"]
PoolCheck --> |可用| Execute["执行调用"]
PoolCheck --> |不可用| WaitOrReject["等待或拒绝"]
Execute --> Timeout{"是否超时?"}
Timeout --> |是| Retry["按策略重试/熔断"]
Timeout --> |否| Success["成功返回"]
Retry --> Timeout
Success --> End(["结束"])
WaitOrReject --> End
```

图表来源
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

章节来源
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

### 协议扩展点：自定义转换器与消息拦截器
- 自定义转换器：通过扩展OpenApiToToolConverter与ToolDefinitionBuilder的扩展点，支持新的工具定义源或输出映射
- 消息拦截器：可在McpController或ToolExecutionHandler处插入拦截逻辑，用于审计、脱敏、缓存命中检测等
- 建议将拦截器与转换器作为可插拔组件，通过配置开关启用/禁用

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)

### 工具执行与处理器
- ToolExecutionHandler负责编排工具执行，根据工具类型选择具体处理器
- HttpToolHandler：对后端HTTP工具进行参数组装、签名、调用与结果映射
- McpNativeToolHandler：对原生MCP工具进行直接调用与结果转换

```mermaid
classDiagram
class ToolExecutionHandler {
+执行工具()
}
class HttpToolHandler {
+处理HTTP工具()
}
class McpNativeToolHandler {
+处理原生MCP工具()
}
class BackendHttpClient {
+发起HTTP调用()
}
class McpUpstreamClient {
+发起MCP调用()
}
ToolExecutionHandler --> HttpToolHandler : "委派"
ToolExecutionHandler --> McpNativeToolHandler : "委派"
HttpToolHandler --> BackendHttpClient : "使用"
McpNativeToolHandler --> McpUpstreamClient : "使用"
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 安全配置、访问控制与流量控制
- API Key鉴权：ApiKeyAuthWebFilter提取并校验API Key，结合ApiKeyReactiveAuthenticationManager完成认证
- 策略评估：ReactiveSecurityPolicyEvaluator统一评估限流、IP白名单、时间窗口等策略
- 限流与风控：RedisRateLimitPolicy基于Redis计数实现分布式限流；IpWhitelistPolicy与TimeWindowPolicy提供额外保护
- 安全配置：SecurityConfig集中管理安全过滤链与策略生效范围

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant AuthMgr as "ApiKeyReactiveAuthenticationManager"
participant Eval as "ReactiveSecurityPolicyEvaluator"
participant Limit as "RedisRateLimitPolicy"
participant IPWL as "IpWhitelistPolicy"
participant TW as "TimeWindowPolicy"
Client->>Filter : "请求(含API Key)"
Filter->>AuthMgr : "认证API Key"
AuthMgr-->>Filter : "认证结果"
Filter->>Eval : "策略评估"
Eval->>Limit : "检查限流"
Eval->>IPWL : "检查IP白名单"
Eval->>TW : "检查时间窗口"
Eval-->>Filter : "评估结果"
Filter-->>Client : "通过/拒绝"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)

### 集群与会话管理
- RedisSessionRegistry：维护跨节点的会话信息，支持会话共享与失效通知
- RedisSharedTransportProvider：提供基于Redis的共享传输通道，降低多实例间重复连接
- 工具同步：ClusterToolSyncPublisher与ClusterToolSyncListener实现工具定义的增量同步，保障集群一致性

章节来源
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)

### 调试、日志与监控
- 调试：ActuatorConfig暴露健康检查与指标端点，便于集成监控系统
- 日志：建议为MCP控制器、工具执行、上游调用与安全策略评估添加结构化日志，包含请求ID、工具名、耗时、状态码等
- 指标：关注QPS、延迟分布、错误率、连接池利用率、重试与熔断触发次数

章节来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

## 依赖关系分析
- 组件耦合
  - McpController依赖工具注册与服务、执行处理器
  - ToolExecutionHandler依赖具体处理器与上游客户端
  - 安全过滤器与策略评估器形成松耦合的策略体系
- 外部依赖
  - Redis用于会话、限流与工具同步
  - 响应式HTTP客户端用于上游MCP与后端HTTP调用
- 潜在循环依赖
  - 应避免在工具注册与同步之间形成循环引用，建议使用事件驱动解耦

```mermaid
graph TB
A["McpController"] --> B["ToolExecutionHandler"]
B --> C["HttpToolHandler"]
B --> D["McpNativeToolHandler"]
C --> E["BackendHttpClient"]
D --> F["McpUpstreamClient"]
A --> G["McpToolRegistrationService"]
G --> H["OpenApiToToolConverter"]
G --> I["ToolDefinitionBuilder"]
J["ApiKeyAuthWebFilter"] --> K["ReactiveSecurityPolicyEvaluator"]
K --> L["RedisRateLimitPolicy"]
K --> M["IpWhitelistPolicy"]
K --> N["TimeWindowPolicy"]
O["RedisSessionRegistry"] --> P["RedisSharedTransportProvider"]
Q["ClusterToolSyncPublisher"] --> R["ClusterToolSyncListener"]
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

## 性能考虑
- 连接池与超时
  - 合理设置连接池大小与空闲回收策略，避免资源耗尽
  - 区分读/写超时与连接建立超时，匹配上游服务SLA
- 重试与熔断
  - 幂等接口允许有限次重试，非幂等接口谨慎使用
  - 熔断阈值与恢复窗口需结合业务容忍度调整
- 缓存与去重
  - 对工具定义与热点查询结果进行缓存，减少上游压力
- 异步与背压
  - 充分利用响应式编程优势，避免阻塞线程
- 集群一致性
  - 工具同步采用增量更新与冲突解决策略，降低网络抖动影响

[本节为通用指导，无需特定文件来源]

## 故障排查指南
- 常见问题定位
  - 鉴权失败：检查API Key有效性、过滤器链顺序与策略评估结果
  - 上游超时：查看连接池状态、超时配置与重试/熔断日志
  - 工具未注册：确认注册服务与同步事件是否正常发布与消费
- 诊断手段
  - 启用Actuator端点，观察健康与指标
  - 增加结构化日志，追踪请求链路（请求ID、工具名、耗时、状态码）
  - 使用Redis监控工具检查限流计数与会话状态

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)

## 结论
MCP Gateway通过清晰的层次划分与可扩展的组件设计，实现了稳定的MCP协议接入、工具注册与执行、安全与流量控制、集群一致性与可观测性。在生产环境中，建议结合业务特征精细化配置连接池、超时与重试策略，完善日志与监控，持续优化性能与稳定性。

[本节为总结，无需特定文件来源]

## 附录
- 配置项参考路径
  - 应用主配置：[application.yml](file://src/main/resources/application.yml)
  - 开发环境配置：[application-dev.yml](file://src/main/resources/application-dev.yml)
- 关键组件路径
  - 协议控制器：[McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
  - 工具执行：[ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
  - 工具注册：[McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
  - 转换器与构建器：[OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)、[ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
  - 上游客户端：[McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
  - HTTP客户端：[BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
  - 安全过滤器与策略：[ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)、[ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)、[RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)、[IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)、[TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
  - 集群与会话：[RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)、[RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)、[ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)、[ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)
  - 配置与监控：[WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)、[ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)、[SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)、[ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)、[ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
