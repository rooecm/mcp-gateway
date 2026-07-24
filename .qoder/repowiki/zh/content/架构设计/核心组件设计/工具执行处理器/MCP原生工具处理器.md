# MCP原生工具处理器

<cite>
**本文引用的文件**   
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [application.yml](file://src/main/resources/application.yml)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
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
本文件面向“MCP原生工具处理器”的实现与使用，聚焦以下目标：
- 解释MCP原生工具处理器的架构设计与实现原理
- 说明MCP协议消息的序列化/反序列化过程
- 阐述客户端连接管理、会话保持与消息路由机制
- 记录工具发现、能力协商与版本兼容性处理
- 解释异步消息处理、错误传播与超时控制策略
- 提供配置示例与集成指南
- 给出调试与性能监控方法

## 项目结构
围绕MCP原生工具处理器，关键代码分布在如下包中：
- mcp.tool.handler：工具处理器入口（McpNativeToolHandler）
- mcp.tool：工具执行编排与注册（ToolExecutionHandler、McpToolRegistrationService）
- entity/repository：MCP原生工具实体与持久化（ToolMcpNative、ToolMcpNativeRepository）
- mcp.controller：MCP控制器（McpController）
- config：弹性与集群传输配置（ResilienceConfig、ClusterTransportConfig）
- cluster：基于Redis的共享传输与会话注册（RedisSharedTransportProvider、RedisSessionRegistry）

```mermaid
graph TB
subgraph "MCP工具层"
A["McpNativeToolHandler<br/>原生工具处理器"]
B["ToolExecutionHandler<br/>执行编排"]
C["McpToolRegistrationService<br/>工具注册服务"]
D["DatabaseToolSpecificationProvider<br/>规范提供者"]
end
subgraph "数据层"
E["ToolMcpNative<br/>实体"]
F["ToolMcpNativeRepository<br/>仓储"]
end
subgraph "网关与控制面"
G["McpController<br/>MCP控制器"]
H["ResilienceConfig<br/>弹性配置"]
I["ClusterTransportConfig<br/>集群传输配置"]
end
subgraph "集群与共享状态"
J["RedisSharedTransportProvider<br/>共享传输"]
K["RedisSessionRegistry<br/>会话注册"]
end
A --> B
B --> C
C --> F
F --> E
G --> A
H --> A
I --> J
J --> K
```

图表来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

章节来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

## 核心组件
- McpNativeToolHandler：MCP原生工具的处理器入口，负责将外部调用转换为内部工具执行流程。
- ToolExecutionHandler：统一编排工具执行，包括参数校验、上下文构建、下游调用与结果封装。
- McpToolRegistrationService：负责工具发现、注册与元数据维护，支撑能力协商与版本兼容。
- DatabaseToolSpecificationProvider：为数据库相关工具生成规范描述，辅助能力协商。
- ToolMcpNative / ToolMcpNativeRepository：MCP原生工具的实体定义与持久化访问。
- McpController：暴露MCP相关的控制接口，作为请求入口。
- ResilienceConfig：弹性策略配置（重试、熔断、限流等）。
- ClusterTransportConfig / RedisSharedTransportProvider / RedisSessionRegistry：集群级共享传输与会话注册，支持多实例一致性。

章节来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

## 架构总览
下图展示了从MCP控制器到原生工具处理的端到端流程，以及集群共享传输与会话注册的参与点。

```mermaid
sequenceDiagram
participant Client as "MCP客户端"
participant Controller as "McpController"
participant Handler as "McpNativeToolHandler"
participant Exec as "ToolExecutionHandler"
participant Reg as "McpToolRegistrationService"
participant Repo as "ToolMcpNativeRepository"
participant Trans as "RedisSharedTransportProvider"
participant Sess as "RedisSessionRegistry"
Client->>Controller : "发起工具调用"
Controller->>Handler : "路由至原生工具处理器"
Handler->>Exec : "委托执行编排"
Exec->>Reg : "查询工具元数据/能力"
Reg->>Repo : "读取MCP原生工具定义"
Repo-->>Reg : "返回工具定义"
Reg-->>Exec : "返回能力与版本信息"
Exec->>Trans : "通过共享传输发送消息"
Trans->>Sess : "写入/更新会话状态"
Sess-->>Trans : "确认会话已注册"
Trans-->>Exec : "返回执行结果或事件"
Exec-->>Handler : "封装响应"
Handler-->>Controller : "返回标准化结果"
Controller-->>Client : "返回MCP响应"
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

## 详细组件分析

### McpNativeToolHandler（MCP原生工具处理器）
职责与行为
- 接收来自控制器的工具调用请求，解析并映射为内部执行上下文
- 调用执行编排器完成参数校验、上下文注入、下游调用与结果封装
- 与弹性配置协作，确保超时、重试与熔断策略生效

关键交互
- 与ToolExecutionHandler协作进行执行编排
- 受ResilienceConfig约束，应用统一的弹性策略

```mermaid
classDiagram
class McpNativeToolHandler {
+处理工具调用()
-构建执行上下文()
-应用弹性策略()
}
class ToolExecutionHandler {
+编排执行()
+参数校验()
+结果封装()
}
class ResilienceConfig {
+超时配置()
+重试策略()
+熔断策略()
}
McpNativeToolHandler --> ToolExecutionHandler : "委托执行"
McpNativeToolHandler --> ResilienceConfig : "使用弹性策略"
```

图表来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

章节来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

### ToolExecutionHandler（执行编排）
职责与行为
- 统一编排工具执行生命周期：参数校验、上下文构建、下游调用、结果封装
- 与注册服务交互获取工具能力与版本信息，用于能力协商与兼容性检查
- 与共享传输与会话注册协作，保证跨实例的消息路由与会话一致性

```mermaid
flowchart TD
Start(["进入执行编排"]) --> Validate["参数校验与上下文构建"]
Validate --> CapCheck{"能力与版本兼容?"}
CapCheck --> |否| Error["抛出兼容性错误"]
CapCheck --> |是| CallDownstream["调用下游(共享传输)"]
CallDownstream --> Result{"执行成功?"}
Result --> |否| HandleErr["错误传播与重试/熔断"]
Result --> |是| Wrap["结果封装与规范化"]
Wrap --> End(["返回响应"])
HandleErr --> End
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)

### McpToolRegistrationService（工具注册与服务发现）
职责与行为
- 负责工具发现与注册，维护工具元数据与能力描述
- 与数据库规范提供者协作，生成工具规范以支持能力协商
- 与仓储层交互，持久化与读取MCP原生工具定义

```mermaid
classDiagram
class McpToolRegistrationService {
+发现工具()
+注册工具()
+能力协商()
+版本兼容检查()
}
class DatabaseToolSpecificationProvider {
+生成规范()
}
class ToolMcpNativeRepository {
+保存()
+查询()
+删除()
}
class ToolMcpNative {
+工具标识()
+能力描述()
+版本信息()
}
McpToolRegistrationService --> DatabaseToolSpecificationProvider : "生成规范"
McpToolRegistrationService --> ToolMcpNativeRepository : "读写工具定义"
ToolMcpNativeRepository --> ToolMcpNative : "持久化实体"
```

图表来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)

章节来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)

### McpController（MCP控制器）
职责与行为
- 作为MCP请求的入口，负责路由到具体工具处理器
- 与原生工具处理器协作，完成请求分发与响应组装

```mermaid
sequenceDiagram
participant Client as "MCP客户端"
participant Controller as "McpController"
participant Native as "McpNativeToolHandler"
Client->>Controller : "工具调用请求"
Controller->>Native : "路由到原生工具处理器"
Native-->>Controller : "返回处理结果"
Controller-->>Client : "返回标准化响应"
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)

### 集群共享传输与会话注册
职责与行为
- RedisSharedTransportProvider：提供跨实例的共享传输通道，用于消息路由与事件广播
- RedisSessionRegistry：在Redis中注册与维护会话状态，保障多实例间会话一致性与消息可达性

```mermaid
classDiagram
class RedisSharedTransportProvider {
+发送消息()
+订阅事件()
+路由消息()
}
class RedisSessionRegistry {
+注册会话()
+查找会话()
+移除会话()
}
RedisSharedTransportProvider --> RedisSessionRegistry : "维护会话状态"
```

图表来源
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

章节来源
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

## 依赖关系分析
- 组件耦合
  - McpNativeToolHandler强依赖ToolExecutionHandler与ResilienceConfig
  - ToolExecutionHandler依赖McpToolRegistrationService与共享传输/会话注册
  - McpToolRegistrationService依赖DatabaseToolSpecificationProvider与ToolMcpNativeRepository
- 外部依赖
  - Redis用于共享传输与会话注册
  - 数据库用于工具定义的持久化

```mermaid
graph LR
Handler["McpNativeToolHandler"] --> Exec["ToolExecutionHandler"]
Exec --> Reg["McpToolRegistrationService"]
Reg --> Spec["DatabaseToolSpecificationProvider"]
Reg --> Repo["ToolMcpNativeRepository"]
Exec --> Trans["RedisSharedTransportProvider"]
Trans --> Sess["RedisSessionRegistry"]
```

图表来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

章节来源
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

## 性能考虑
- 异步与背压
  - 通过共享传输与会话注册实现跨实例异步消息传递，避免同步阻塞
- 弹性与容错
  - 利用弹性配置统一设置超时、重试与熔断，降低下游抖动影响
- 缓存与去重
  - 对工具元数据与能力信息进行缓存，减少重复查询
- 资源隔离
  - 按工具集合或租户维度隔离执行上下文，防止热点工具占用过多资源

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见问题定位
  - 工具未注册或能力缺失：检查工具注册服务与仓储层是否成功持久化与加载
  - 会话不一致：核对Redis会话注册状态与共享传输订阅是否正常
  - 超时与熔断：查看弹性配置与实际执行耗时，调整阈值与重试策略
- 日志与追踪
  - 在控制器与处理器入口添加关键路径日志
  - 在共享传输与会话注册处增加事件日志，便于跨实例问题定位
- 快速恢复
  - 临时降级：关闭非关键工具或切换只读模式
  - 回滚版本：在能力协商失败时回退到兼容版本

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

## 结论
MCP原生工具处理器通过清晰的层次划分与职责分离，实现了从控制器到工具执行的完整链路。借助工具注册与服务发现、能力协商与版本兼容、共享传输与会话注册、以及弹性策略，系统具备良好的可扩展性与稳定性。建议在生产环境中完善日志与监控，持续优化超时与重试策略，确保在高并发与不稳定下游场景下的可靠性。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 配置示例与集成指南
- 基础配置
  - 在应用配置文件中启用MCP相关开关与默认值
  - 配置弹性策略（超时、重试、熔断）
- 集群与共享传输
  - 配置Redis连接与共享传输参数
  - 初始化会话注册表，确保多实例一致性
- 工具注册
  - 通过管理接口或批处理脚本注册MCP原生工具
  - 验证工具能力与版本兼容性

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterTransportConfig.java](file://src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)

### 调试工具与性能监控
- 调试工具
  - 使用控制器接口进行工具调用测试
  - 在共享传输与会话注册处输出事件日志，辅助定位跨实例问题
- 性能监控
  - 采集工具执行耗时、成功率与错误分布
  - 监控Redis会话注册数量与共享传输吞吐
  - 结合弹性指标（重试次数、熔断触发）评估系统健康度

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [RedisSharedTransportProvider.java](file://src/main/java/com/mcpgateway/cluster/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://src/main/java/com/mcpgateway/cluster/RedisSessionRegistry.java)
