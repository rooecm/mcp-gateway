# MCP上游客户端

<cite>
**本文引用的文件**   
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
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
本文件面向“MCP上游客户端”的构建与使用，聚焦于 McpUpstreamClient 的设计与实现。文档覆盖以下主题：
- MCP协议连接管理、会话保持与负载均衡策略
- 客户端生命周期、连接池配置与超时处理
- 握手流程、消息路由与错误处理机制
- 认证授权与安全考量
- 配置项、性能调优与故障恢复策略
- 监控指标、调试技巧与可测试性（含Mock方案）

## 项目结构
围绕MCP上游客户端的关键代码位于 gateway.client 与 mcp.tool 包中，并与安全、响应式HTTP客户端及配置模块紧密协作。下图给出与MCP上游客户端相关的源码位置概览。

```mermaid
graph TB
subgraph "网关入口"
MC["McpController"]
end
subgraph "工具执行层"
TEH["ToolExecutionHandler"]
HTH["HttpToolHandler"]
end
subgraph "上游客户端"
MUC["McpUpstreamClient"]
BHC["BackendHttpClient"]
end
subgraph "HTTP与弹性"
WCC["WebClientConfig"]
RC["ResilienceConfig"]
end
subgraph "安全"
SC["SecurityConfig"]
AF["ApiKeyAuthWebFilter"]
AM["ApiKeyReactiveAuthenticationManager"]
end
subgraph "配置"
AYML["application.yml"]
ADYML["application-dev.yml"]
end
MC --> TEH
TEH --> HTH
HTH --> MUC
MUC --> BHC
BHC --> WCC
MUC --> RC
MC --> SC
MC --> AF
AF --> AM
MC --> AYML
MC --> ADYML
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

## 核心组件
- McpUpstreamClient：封装对MCP上游服务的调用，负责连接复用、请求编排、重试与熔断降级、以及必要的鉴权头注入。
- BackendHttpClient：基于响应式WebClient的上游HTTP客户端抽象，提供统一的请求发送能力。
- WebClientConfig：集中配置WebClient实例（连接池、超时、编解码等）。
- ResilienceConfig：定义重试、熔断、限流等弹性策略。
- 安全相关：SecurityConfig、ApiKeyAuthWebFilter、ApiKeyReactiveAuthenticationManager 共同完成API Key校验与上下文传播。
- 工具执行链路：McpController -> ToolExecutionHandler -> HttpToolHandler -> McpUpstreamClient -> BackendHttpClient。

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)

## 架构总览
下图展示了从网关入口到MCP上游的完整调用链，包括安全校验、工具路由、上游客户端与弹性策略的交互。

```mermaid
sequenceDiagram
participant Client as "外部客户端"
participant Controller as "McpController"
participant Exec as "ToolExecutionHandler"
participant Handler as "HttpToolHandler"
participant Upstream as "McpUpstreamClient"
participant HTTP as "BackendHttpClient"
participant Sec as "ApiKeyAuthWebFilter / AuthManager"
Client->>Controller : "发起MCP工具调用"
Controller->>Sec : "鉴权(校验API Key)"
Sec-->>Controller : "鉴权结果"
Controller->>Exec : "路由到具体工具处理器"
Exec->>Handler : "选择并执行业务逻辑"
Handler->>Upstream : "构造上游请求(携带鉴权信息)"
Upstream->>HTTP : "发送请求(应用重试/熔断)"
HTTP-->>Upstream : "返回响应或异常"
Upstream-->>Handler : "标准化响应/错误"
Handler-->>Exec : "业务结果"
Exec-->>Controller : "统一结果封装"
Controller-->>Client : "返回最终响应"
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

## 详细组件分析

### McpUpstreamClient 设计
- 职责边界
  - 上游连接管理：复用底层HTTP连接，避免频繁握手开销。
  - 会话保持：在请求上下文中传递必要标识，确保上游侧会话一致性（如Cookie/Token透传）。
  - 负载均衡：当存在多个上游实例时，通过后端服务发现或配置进行多目标选择（例如轮询或最少活跃数）。
  - 超时与重试：结合弹性配置，为不同操作设置合理的超时与重试次数。
  - 错误处理：将上游异常转换为网关内部错误模型，便于上层统一处理。
- 关键流程
  - 构建请求：合并路径、查询参数、头部（包含鉴权）、负载体。
  - 执行调用：委托给BackendHttpClient，应用弹性策略。
  - 结果映射：将上游响应转换为标准结构，记录必要指标。
- 可观测性
  - 埋点：请求开始/结束时间、耗时、状态码、上游地址、失败原因。
  - 指标：QPS、P99延迟、错误率、重试次数、熔断触发次数。

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

#### 类关系图
```mermaid
classDiagram
class McpUpstreamClient {
+ "发送上游请求()"
+ "解析响应()"
+ "应用弹性策略()"
+ "注入鉴权头()"
}
class BackendHttpClient {
+ "执行HTTP请求()"
+ "配置连接池/超时()"
}
class ResilienceConfig {
+ "重试策略()"
+ "熔断策略()"
+ "限流策略()"
}
class WebClientConfig {
+ "创建WebClient()"
+ "全局编解码器()"
}
McpUpstreamClient --> BackendHttpClient : "委托HTTP调用"
McpUpstreamClient --> ResilienceConfig : "读取弹性策略"
BackendHttpClient --> WebClientConfig : "使用WebClient实例"
```

图表来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)

### 连接管理与会话保持
- 连接管理
  - 基于WebClient的连接池：复用TCP连接，减少握手成本；合理设置最大连接数、空闲回收与连接存活时间。
  - 超时控制：连接建立、读写、整体请求均应有独立超时，避免资源被长时间占用。
- 会话保持
  - 透传上游会话标识：如Cookie、Authorization等，保证同一会话的请求命中同一上游实例或共享会话存储。
  - 粘性会话：若上游无共享会话存储，可通过一致性哈希或会话绑定策略实现粘性路由。

章节来源
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 负载均衡策略
- 策略类型
  - 轮询：简单均匀分发，适合无状态上游。
  - 最少活跃连接：优先选择当前负载较低的上游实例。
  - 一致性哈希：用于需要会话粘性的场景。
- 实现要点
  - 动态实例列表：支持配置中心或服务发现更新。
  - 健康检查：剔除不健康节点，快速感知故障。
  - 权重分配：按容量或地域差异调整权重。

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 生命周期管理
- 启动阶段
  - 初始化WebClient与连接池。
  - 加载弹性策略与上游实例列表。
- 运行阶段
  - 按需创建/复用连接。
  - 周期性健康检查与实例维护。
- 关闭阶段
  - 优雅关闭连接池，等待未完成请求完成或超时中断。

章节来源
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 握手过程与消息路由
- 握手过程
  - 首次连接：建立TCP/TLS连接，完成HTTP握手，必要时进行身份验证。
  - 会话初始化：根据业务需求发送初始化消息，获取会话ID或令牌。
- 消息路由
  - 根据工具名称或路径前缀路由到对应处理器。
  - 在处理器内组装上游请求，携带会话上下文。

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 错误处理机制
- 分类
  - 网络异常：连接失败、超时、DNS解析失败。
  - 业务异常：上游返回非成功状态码、校验失败。
  - 系统异常：内存不足、线程池饱和。
- 处理策略
  - 重试：针对瞬时错误（如5xx、超时）进行有限次重试。
  - 熔断：连续失败达到阈值后快速失败，避免雪崩。
  - 降级：返回默认值或友好提示，保障用户体验。
  - 告警：记录错误详情与上下文，触发监控告警。

章节来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 认证授权流程与安全考虑
- 鉴权流程
  - API Key校验：在过滤器中校验请求头中的API Key，通过后写入安全上下文。
  - 上下文传播：将已认证的上下文传递给下游处理器与上游客户端。
- 安全建议
  - 最小权限：仅授予必要的工具访问权限。
  - 传输加密：强制HTTPS与TLS证书校验。
  - 敏感信息保护：避免在日志中输出密钥或令牌。
  - 速率限制：防止滥用与DDoS攻击。

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 配置选项与性能调优
- 连接池
  - 最大连接数、每主机最大连接数、连接空闲回收周期。
- 超时
  - 连接超时、读超时、写超时、整体请求超时。
- 弹性
  - 重试次数、退避策略、熔断阈值与恢复窗口。
- 监控
  - 启用指标导出（如Prometheus），暴露关键指标端点。
- 调优建议
  - 根据上游吞吐与延迟调整连接池大小。
  - 合理设置超时，避免长尾请求拖垮系统。
  - 针对不同工具设置差异化弹性策略。

章节来源
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

### 故障恢复策略
- 自动重试：指数退避+抖动，避免重试风暴。
- 熔断与半开：失败率高时熔断，一段时间后尝试放行少量请求探测恢复。
- 隔离：对不同上游或工具进行线程池或信号量隔离，防止相互影响。
- 回退：在不可用时返回缓存或默认响应，提升可用性。

章节来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 连接监控、指标收集与调试技巧
- 监控指标
  - 请求计数、成功率、延迟分位、错误分类、重试次数、熔断状态。
- 调试技巧
  - 开启详细日志（脱敏），记录请求ID、上游地址、耗时与错误堆栈。
  - 使用分布式追踪ID串联上下游调用。
  - 压测验证连接池与超时配置是否合理。

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [application.yml](file://src/main/resources/application.yml)

### 可测试性与Mock实现方案
- 单元测试
  - Mock BackendHttpClient，验证McpUpstreamClient在不同响应下的行为。
  - 模拟弹性策略，验证重试与熔断分支。
- 集成测试
  - 使用嵌入式HTTP服务器模拟上游，端到端验证路由与鉴权。
- Mock建议
  - 提供轻量Mock实现，替换真实HTTP客户端。
  - 注入测试专用的弹性策略与配置。

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

## 依赖关系分析
下图展示MCP上游客户端与其依赖模块之间的耦合关系。

```mermaid
graph LR
MUC["McpUpstreamClient"] --> BHC["BackendHttpClient"]
MUC --> RC["ResilienceConfig"]
BHC --> WCC["WebClientConfig"]
MC["McpController"] --> TEH["ToolExecutionHandler"]
TEH --> HTH["HttpToolHandler"]
HTH --> MUC
MC --> SEC["SecurityConfig"]
MC --> AF["ApiKeyAuthWebFilter"]
AF --> AM["ApiKeyReactiveAuthenticationManager"]
```

图表来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

## 性能考虑
- 连接池尺寸应与上游吞吐能力匹配，避免过度竞争或资源浪费。
- 合理设置超时，区分连接、读写与整体请求超时，避免长尾阻塞。
- 针对不同工具设置差异化弹性策略，降低误伤面。
- 启用连接复用与Keep-Alive，减少握手开销。
- 使用异步非阻塞IO，提高并发处理能力。

[本节为通用指导，无需特定文件引用]

## 故障排查指南
- 常见问题定位
  - 连接失败：检查DNS、防火墙、证书与端口可达性。
  - 超时：确认上游处理时间与网络质量，调整超时与重试。
  - 鉴权失败：核对API Key、作用域与权限策略。
  - 熔断触发：查看错误率与阈值，评估是否需要扩容或优化上游。
- 日志与追踪
  - 开启请求级日志与追踪ID，关联上下游调用。
  - 关注错误堆栈与关键指标变化趋势。
- 恢复步骤
  - 临时降级：关闭非必要功能，降低负载。
  - 滚动重启：清理连接池与缓存，恢复服务。
  - 灰度发布：逐步放量，观察稳定性。

章节来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

## 结论
MCP上游客户端以McpUpstreamClient为核心，结合WebClient连接池与弹性策略，实现了高效、稳定且安全的上游调用。通过完善的鉴权、路由、错误处理与监控能力，可在复杂生产环境中提供可靠的MCP协议接入。建议在上线前充分压测与演练，持续优化连接池与弹性参数，保障高可用与低延迟。

[本节为总结，无需特定文件引用]

## 附录
- 配置参考
  - application.yml：全局配置项（如日志级别、基础超时等）。
  - application-dev.yml：开发环境特化配置（如调试开关、宽松策略）。
- 最佳实践清单
  - 明确超时与重试边界，避免无限重试。
  - 使用追踪ID贯穿全链路，便于问题定位。
  - 定期审查安全策略与权限范围，遵循最小权限原则。

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)