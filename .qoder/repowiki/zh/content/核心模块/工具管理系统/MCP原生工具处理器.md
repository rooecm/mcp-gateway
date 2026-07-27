# MCP原生工具处理器

<cite>
**本文引用的文件**   
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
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
本文件面向“MCP原生工具处理器”的实现与集成，系统性阐述以下要点：
- MCP原生工具的实体定义、字段含义与配置项
- McpNativeToolHandler的处理流程（握手、消息传递、会话保持）
- McpUpstreamClient的上游MCP服务客户端实现要点
- MCP原生工具的注册与发现机制
- 与HTTP工具的区别及适用场景
- 配置示例与最佳实践

## 项目结构
围绕MCP原生工具的关键代码分布在如下包中：
- entity：数据模型（如 ToolMcpNative）
- mcp/tool：工具执行与注册（McpNativeToolHandler、McpToolRegistrationService、ToolExecutionHandler）
- gateway/client：上游通信（McpUpstreamClient）
- management/controller：管理端接口（ToolController、ConsoleToolController）
- resources：应用配置（application.yml）

```mermaid
graph TB
subgraph "实体层"
A["ToolMcpNative"]
B["ToolHttp"]
end
subgraph "工具处理层"
C["McpNativeToolHandler"]
D["HttpToolHandler"]
E["ToolExecutionHandler"]
F["McpToolRegistrationService"]
end
subgraph "网关客户端"
G["McpUpstreamClient"]
end
subgraph "管理控制层"
H["ToolController"]
I["ConsoleToolController"]
end
subgraph "配置"
J["application.yml"]
end
A --> C
B --> D
C --> G
D --> E
F --> C
H --> F
I --> F
J --> F
```

图表来源
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [application.yml](file://src/main/resources/application.yml)

章节来源
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [application.yml](file://src/main/resources/application.yml)

## 核心组件
本节聚焦MCP原生工具相关核心类及其职责：
- ToolMcpNative：MCP原生工具的持久化实体，承载MCP服务地址、协议配置、会话标识等元信息。
- McpNativeToolHandler：MCP原生工具的执行处理器，负责与上游MCP服务进行协议交互、消息路由与会话管理。
- McpUpstreamClient：封装对上游MCP服务的调用细节（连接、握手、请求/响应）。
- McpToolRegistrationService：负责MCP原生工具的注册与发现，将持久化工具映射为可执行工具。
- ToolExecutionHandler：统一工具执行入口，根据工具类型分发到具体处理器。

章节来源
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)

## 架构总览
下图展示了从管理端注册到运行时执行的端到端流程，以及MCP原生工具与HTTP工具在架构上的差异。

```mermaid
sequenceDiagram
participant Admin as "管理端"
participant API as "ToolController/ConsoleToolController"
participant Reg as "McpToolRegistrationService"
participant Exec as "ToolExecutionHandler"
participant Handler as "McpNativeToolHandler"
participant Up as "McpUpstreamClient"
participant Srv as "上游MCP服务"
Admin->>API : "创建/更新MCP原生工具"
API->>Reg : "注册工具(含实体)"
Reg-->>Admin : "注册成功"
Note over Admin,Reg : "工具注册后进入发现列表"
Client->>Exec : "调用工具(按名称)"
Exec->>Handler : "分派至MCP原生处理器"
Handler->>Up : "建立/复用会话并发送请求"
Up->>Srv : "MCP协议握手与消息传递"
Srv-->>Up : "返回结果"
Up-->>Handler : "解析响应"
Handler-->>Exec : "标准化结果"
Exec-->>Client : "返回执行结果"
```

图表来源
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

## 详细组件分析

### 实体：ToolMcpNative
- 作用：描述一个MCP原生工具的配置与运行元数据。
- 关键字段（概念性说明）：
  - 服务地址：上游MCP服务的可达地址（如WebSocket/HTTP端点）。
  - 协议配置：包括版本、传输方式、鉴权参数等。
  - 会话管理：会话ID、超时、重试策略等。
  - 工具元信息：名称、描述、输入输出Schema等。
- 设计要点：
  - 与数据库持久化映射，便于管理端增删改查。
  - 作为注册与发现的输入，驱动运行时处理器实例化。

章节来源
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)

### 处理器：McpNativeToolHandler
- 职责：
  - 接收来自统一执行器的工具调用。
  - 基于ToolMcpNative完成与上游MCP服务的握手、消息传递与会话保持。
  - 将上游响应转换为统一的执行结果。
- 关键流程：
  - 初始化/获取会话：若会话不存在则发起握手；否则复用已有会话。
  - 构建请求：依据工具Schema组装参数。
  - 发送与等待：通过McpUpstreamClient发送消息并等待响应。
  - 错误处理：网络异常、协议不匹配、超时等情形的降级与上报。
  - 资源释放：会话关闭或回收策略。

```mermaid
flowchart TD
Start(["进入处理器"]) --> LoadCfg["加载ToolMcpNative配置"]
LoadCfg --> SessionCheck{"是否存在有效会话?"}
SessionCheck --> |否| Handshake["发起MCP握手"]
SessionCheck --> |是| BuildReq["构建请求消息"]
Handshake --> NewSession["保存会话上下文"]
NewSession --> BuildReq
BuildReq --> Send["通过McpUpstreamClient发送"]
Send --> Resp{"收到响应?"}
Resp --> |是| MapResp["映射为标准结果"]
Resp --> |否| HandleErr["记录错误并返回失败"]
MapResp --> End(["返回结果"])
HandleErr --> End
```

图表来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

章节来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)

### 上游客户端：McpUpstreamClient
- 职责：
  - 封装与上游MCP服务的底层通信（连接、握手、消息收发）。
  - 维护会话状态（如会话ID、令牌、心跳等）。
  - 提供重试、超时、熔断等可靠性保障。
- 关键点：
  - 握手阶段：协商协议版本、能力集、认证信息。
  - 消息阶段：序列化/反序列化、请求-响应关联（如ID映射）。
  - 生命周期：连接池/单例、优雅关闭、异常恢复。

```mermaid
classDiagram
class McpUpstreamClient {
+ "建立连接()"
+ "握手()"
+ "发送请求(消息)"
+ "接收响应(消息)"
+ "关闭会话()"
}
class ToolMcpNative {
+ "服务地址"
+ "协议配置"
+ "会话管理"
}
McpUpstreamClient --> ToolMcpNative : "使用配置"
```

图表来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)

章节来源
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 注册与发现：McpToolRegistrationService
- 职责：
  - 从持久化存储读取MCP原生工具定义。
  - 将工具注册到运行时发现列表，供执行器查找。
  - 支持动态刷新（监听变更事件或定时同步）。
- 与控制器协作：
  - 管理端通过ToolController/ConsoleToolController提交工具配置。
  - 注册服务校验并落库，随后更新内存中的工具清单。

```mermaid
sequenceDiagram
participant UI as "管理端UI"
participant Ctrl as "ToolController/ConsoleToolController"
participant Reg as "McpToolRegistrationService"
participant DB as "持久化存储"
participant List as "运行时工具清单"
UI->>Ctrl : "提交MCP原生工具"
Ctrl->>Reg : "注册请求"
Reg->>DB : "保存/更新实体"
DB-->>Reg : "确认"
Reg->>List : "更新内存清单"
Reg-->>Ctrl : "注册成功"
Ctrl-->>UI : "返回成功"
```

图表来源
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)

章节来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)

### 统一执行入口：ToolExecutionHandler
- 职责：
  - 根据工具类型选择具体处理器（MCP原生/HTTP等）。
  - 统一入参校验、出参转换、日志与指标采集。
- 与处理器关系：
  - 对MCP原生工具，分派到McpNativeToolHandler。
  - 对其他类型工具，分派到对应处理器（如HttpToolHandler）。

```mermaid
classDiagram
class ToolExecutionHandler {
+ "执行(工具名, 参数)"
}
class McpNativeToolHandler
class HttpToolHandler
ToolExecutionHandler --> McpNativeToolHandler : "MCP原生"
ToolExecutionHandler --> HttpToolHandler : "HTTP"
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)

## 依赖关系分析
- 低耦合高内聚：
  - 处理器仅依赖实体与上游客户端，避免直接访问存储。
  - 注册服务集中管理工具生命周期，降低散点式逻辑。
- 外部依赖：
  - 上游MCP服务：需保证握手与消息语义一致。
  - 管理端控制器：提供工具配置的CRUD入口。
- 潜在风险：
  - 会话泄漏：需在异常路径确保会话关闭。
  - 循环依赖：注册服务不应反向依赖处理器。

```mermaid
graph LR
Entity["ToolMcpNative"] --> Handler["McpNativeToolHandler"]
Handler --> Upstream["McpUpstreamClient"]
Controller["ToolController/ConsoleToolController"] --> Reg["McpToolRegistrationService"]
Reg --> Handler
Exec["ToolExecutionHandler"] --> Handler
```

图表来源
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)

章节来源
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)

## 性能考虑
- 连接与会话复用：
  - 合理设置连接池大小与会话存活时间，避免频繁握手开销。
- 超时与重试：
  - 针对上游慢响应设置合理的超时阈值与退避重试策略。
- 背压与限流：
  - 在高并发场景下结合队列与限流保护上游服务。
- 监控与度量：
  - 记录握手耗时、消息往返时延、错误率等关键指标。

[本节为通用指导，无需源码引用]

## 故障排查指南
- 常见问题定位：
  - 握手失败：检查服务地址、协议版本、鉴权参数。
  - 会话丢失：确认会话ID是否过期或被回收。
  - 消息错乱：核对请求-响应ID映射是否正确。
  - 超时与重试：观察上游延迟与重试次数。
- 建议的排障步骤：
  - 开启调试日志，捕获握手与消息报文。
  - 验证管理端配置与运行时一致性。
  - 隔离测试上游服务连通性与可用性。

章节来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

## 结论
MCP原生工具处理器通过清晰的实体定义、处理器抽象与上游客户端封装，实现了与上游MCP服务的稳定对接。配合注册与发现机制，系统可在管理端灵活配置并在运行时高效执行。相比HTTP工具，MCP原生工具更适合需要长连接、双向通信与复杂会话管理的场景。

[本节为总结性内容，无需源码引用]

## 附录

### 配置示例与最佳实践
- 基础配置项（概念性说明）：
  - 上游MCP服务地址：用于建立连接的端点。
  - 协议版本与传输方式：确保与上游一致。
  - 鉴权参数：如Token、证书等。
  - 会话策略：超时、最大空闲、自动重连。
- 推荐做法：
  - 将敏感配置放入环境变量或密钥管理服务。
  - 为不同环境准备独立配置文件（如开发/生产）。
  - 启用健康检查与告警，及时发现上游不可用。

章节来源
- [application.yml](file://src/main/resources/application.yml)

### 与HTTP工具的区别与适用场景
- 区别概览：
  - 连接模型：MCP原生通常基于长连接/双向通道；HTTP多为短连接/请求-响应。
  - 会话管理：MCP原生更强调会话保持与状态延续；HTTP工具多无状态。
  - 协议复杂度：MCP原生可能包含能力协商、订阅/推送等高级特性。
- 适用场景：
  - 选择MCP原生：需要实时交互、服务端主动推送、复杂会话状态的场景。
  - 选择HTTP工具：简单查询、幂等操作、易于缓存与水平扩展的场景。

章节来源
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
