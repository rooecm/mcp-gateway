# MCP控制器组件

<cite>
**本文引用的文件**   
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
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
本文件面向MCP网关中的MCP控制器组件，系统性阐述其设计架构与实现细节。重点覆盖：
- MCP协议请求的接收、解析与路由机制
- 对不同类型MCP消息（如initialize、tools/list、tools/call等）的处理流程
- 请求验证、参数绑定与响应格式化
- 与工具执行处理器的交互模式与错误处理策略
- 关键方法的调用方式示例（以路径引用形式提供）
- 线程模型与性能优化建议
- 异常处理与日志记录最佳实践

## 项目结构
围绕MCP控制器的相关代码主要分布在以下包中：
- mcp.controller：MCP协议入口控制器
- mcp.tool：工具注册、规范提供与执行处理器
- mcp.converter：将外部定义（如OpenAPI）转换为MCP工具定义
- security.filter：API Key鉴权过滤器
- common.exception：全局异常处理
- config：弹性与运行时配置

```mermaid
graph TB
Client["客户端"] --> Filter["API Key鉴权过滤器<br/>ApiKeyAuthWebFilter"]
Filter --> Controller["MCP控制器<br/>McpController"]
Controller --> RegSvc["工具注册服务<br/>McpToolRegistrationService"]
Controller --> ExecHdlr["工具执行处理器<br/>ToolExecutionHandler"]
ExecHdlr --> HttpHdlr["HTTP工具处理器<br/>HttpToolHandler"]
ExecHdlr --> NativeHdlr["原生MCP工具处理器<br/>McpNativeToolHandler"]
RegSvc --> SpecProv["数据库工具规范提供者<br/>DatabaseToolSpecificationProvider"]
RegSvc --> Conv["OpenAPI到工具转换器<br/>OpenApiToToolConverter"]
Conv --> Builder["工具定义构建器<br/>ToolDefinitionBuilder"]
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

## 核心组件
- McpController：作为MCP协议的统一入口，负责接收请求、鉴权上下文注入、按method字段路由至具体处理逻辑，并构造标准JSON-RPC响应。
- ToolExecutionHandler：统一的工具执行编排层，根据工具类型选择对应处理器，完成参数校验、执行与结果封装。
- ToolHandler接口及实现：抽象不同后端（HTTP、原生MCP）的工具执行能力，屏蔽差异。
- McpToolRegistrationService：维护工具清单与元数据，支持从数据库或OpenAPI动态生成工具定义。
- OpenApiToToolConverter与ToolDefinitionBuilder：将OpenAPI规范转换为MCP工具描述，便于统一管理。
- ApiKeyAuthWebFilter：在控制器之前进行API Key鉴权，确保仅合法请求进入控制器。
- GlobalExceptionHandler：集中捕获并标准化异常为JSON-RPC错误响应。

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 架构总览
下图展示了MCP请求从接入到工具执行的端到端流程，包括鉴权、路由、参数校验、执行与响应封装。

```mermaid
sequenceDiagram
participant C as "客户端"
participant F as "鉴权过滤器<br/>ApiKeyAuthWebFilter"
participant Ctrl as "MCP控制器<br/>McpController"
participant Reg as "工具注册服务<br/>McpToolRegistrationService"
participant Exec as "工具执行处理器<br/>ToolExecutionHandler"
participant H as "工具处理器<br/>Http/McpNative"
C->>F : "发送MCP JSON-RPC请求"
F-->>C : "鉴权失败则返回错误"
F->>Ctrl : "通过鉴权后转发"
Ctrl->>Ctrl : "解析method字段并路由"
alt "initialize"
Ctrl-->>C : "返回初始化信息"
else "tools/list"
Ctrl->>Reg : "获取工具列表"
Reg-->>Ctrl : "工具清单"
Ctrl-->>C : "返回工具列表"
else "tools/call"
Ctrl->>Exec : "执行工具调用"
Exec->>H : "选择并调用具体处理器"
H-->>Exec : "执行结果"
Exec-->>Ctrl : "标准化结果"
Ctrl-->>C : "返回JSON-RPC响应"
end
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

## 详细组件分析

### McpController：协议入口与路由
职责
- 接收MCP JSON-RPC请求，提取method字段进行路由分发
- 处理initialize、tools/list、tools/call三类核心方法
- 组装标准JSON-RPC响应体（包含id、result或error）
- 与工具注册服务与执行处理器协作

关键流程
- initialize：返回服务端能力与版本信息
- tools/list：委托工具注册服务返回当前可用工具清单
- tools/call：委托工具执行处理器完成参数校验、执行与结果封装

请求验证与参数绑定
- 由鉴权过滤器前置完成API Key校验
- 控制器内部对method与params进行基础校验，缺失或非法时返回结构化错误

响应格式化
- 统一包装为JSON-RPC格式，保证id一致性与错误码规范

```mermaid
flowchart TD
Start(["进入控制器"]) --> Parse["解析method与params"]
Parse --> Method{"method类型"}
Method --> |initialize| Init["返回初始化信息"]
Method --> |tools/list| ListTools["调用注册服务获取工具列表"]
Method --> |tools/call| CallTool["调用执行处理器执行工具"]
Init --> Resp["构造JSON-RPC响应"]
ListTools --> Resp
CallTool --> Resp
Resp --> End(["返回响应"])
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)

### ToolExecutionHandler：工具执行编排
职责
- 根据工具类型选择具体处理器（HTTP或原生MCP）
- 统一参数校验、执行与结果封装
- 对外暴露一致的调用接口，屏蔽后端差异

处理器选择与执行
- 依据工具元数据决定使用HttpToolHandler或McpNativeToolHandler
- 执行前进行必要参数校验，执行后统一封装为标准结果对象

错误处理
- 捕获执行期异常，转换为JSON-RPC错误响应
- 记录关键错误上下文以便排障

```mermaid
classDiagram
class ToolExecutionHandler {
+execute(toolId, params) Result
-selectHandler(toolType) ToolHandler
-validateParams(params) void
-wrapResult(data) Result
}
class ToolHandler {
<<interface>>
+invoke(params) Object
}
class HttpToolHandler {
+invoke(params) Object
}
class McpNativeToolHandler {
+invoke(params) Object
}
ToolExecutionHandler --> ToolHandler : "选择并调用"
ToolHandler <|-- HttpToolHandler
ToolHandler <|-- McpNativeToolHandler
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)

### 工具注册与规范转换
职责
- 维护工具清单与元数据，支持动态加载
- 从数据库或OpenAPI规范生成工具定义，统一纳入MCP工具目录

关键组件
- McpToolRegistrationService：聚合工具来源，提供工具查询与更新能力
- DatabaseToolSpecificationProvider：从数据库读取工具配置
- OpenApiToToolConverter与ToolDefinitionBuilder：将OpenAPI转为MCP工具定义

```mermaid
classDiagram
class McpToolRegistrationService {
+listTools() Tool[]
+getTool(id) Tool
-refreshFromSources() void
}
class DatabaseToolSpecificationProvider {
+provide() ToolSpec[]
}
class OpenApiToToolConverter {
+convert(openapi) Tool[]
}
class ToolDefinitionBuilder {
+build(spec) Tool
}
McpToolRegistrationService --> DatabaseToolSpecificationProvider : "读取数据库工具"
McpToolRegistrationService --> OpenApiToToolConverter : "转换OpenAPI"
OpenApiToToolConverter --> ToolDefinitionBuilder : "构建定义"
```

图表来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)

章节来源
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)

### 鉴权与安全过滤
职责
- 在控制器之前拦截请求，校验API Key
- 将认证上下文注入后续处理链

```mermaid
sequenceDiagram
participant C as "客户端"
participant F as "鉴权过滤器"
participant Ctrl as "MCP控制器"
C->>F : "携带API Key的请求"
F-->>C : "鉴权失败返回错误"
F->>Ctrl : "鉴权通过后转发"
Ctrl-->>C : "业务响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)

### 异常处理与错误响应
职责
- 集中捕获控制器与处理器抛出的异常
- 将异常转换为JSON-RPC错误格式，包含错误码与消息

```mermaid
flowchart TD
Throw["抛出异常"] --> Catch["全局异常处理器捕获"]
Catch --> Map["映射为JSON-RPC错误"]
Map --> Log["记录错误日志"]
Log --> Return["返回错误响应"]
```

图表来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 依赖关系分析
- 控制器依赖鉴权过滤器、工具注册服务与执行处理器
- 执行处理器依赖具体工具处理器（HTTP、原生MCP）
- 工具注册服务依赖数据库规范提供者与OpenAPI转换器
- 全局异常处理器贯穿整个请求链路

```mermaid
graph LR
Filter["ApiKeyAuthWebFilter"] --> Controller["McpController"]
Controller --> RegSvc["McpToolRegistrationService"]
Controller --> ExecHdlr["ToolExecutionHandler"]
ExecHdlr --> HttpHdlr["HttpToolHandler"]
ExecHdlr --> NativeHdlr["McpNativeToolHandler"]
RegSvc --> SpecProv["DatabaseToolSpecificationProvider"]
RegSvc --> Conv["OpenApiToToolConverter"]
Conv --> Builder["ToolDefinitionBuilder"]
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [DatabaseToolSpecificationProvider.java](file://src/main/java/com/mcpgateway/mcp/tool/DatabaseToolSpecificationProvider.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

## 性能考虑
- 线程模型
  - 基于Spring WebFlux的响应式栈，默认采用事件循环线程模型，适合高并发I/O场景
  - 避免在控制器与处理器中进行阻塞操作，优先使用异步与背压
- 超时与重试
  - 通过弹性配置（ResilienceConfig）设置超时、熔断与重试策略，保护上游依赖
- 缓存与预取
  - 工具清单可考虑缓存以减少频繁查询数据库或解析OpenAPI
- 连接池与资源复用
  - HTTP处理器应复用连接池，减少握手开销
- 监控与指标
  - 结合Actuator暴露关键指标，观察延迟与错误率

章节来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [application.yml](file://src/main/resources/application.yml)

## 故障排查指南
- 鉴权失败
  - 检查API Key是否正确传递且未被禁用
  - 查看鉴权过滤器日志定位原因
- 参数校验错误
  - 确认tools/call的params结构与schema匹配
  - 关注全局异常处理器输出的错误码与消息
- 工具执行异常
  - 检查具体工具处理器（HTTP或原生MCP）的上游依赖可用性
  - 查看执行处理器的错误日志与堆栈
- 性能问题
  - 检查超时与重试配置是否合理
  - 评估是否存在阻塞调用或未释放的资源

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

## 结论
MCP控制器组件通过清晰的职责分层与响应式架构，实现了MCP协议的高效处理。控制器负责协议路由与响应封装，执行处理器统一编排工具调用，注册服务与转换器支撑工具定义的动态管理。配合鉴权过滤器与全局异常处理器，系统具备良好的安全性与健壮性。在生产环境中，建议结合弹性配置与监控指标持续优化性能与稳定性。

## 附录
- 关键方法调用示例（以路径引用形式）
  - 初始化请求处理：[McpController.initialize](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
  - 工具列表获取：[McpController.toolsList](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
  - 工具调用执行：[McpController.toolsCall](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
  - 工具执行编排：[ToolExecutionHandler.execute](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
  - HTTP工具调用：[HttpToolHandler.invoke](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
  - 原生MCP工具调用：[McpNativeToolHandler.invoke](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
  - 工具注册与刷新：[McpToolRegistrationService.listTools](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
  - OpenAPI转换：[OpenApiToToolConverter.convert](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
  - 工具定义构建：[ToolDefinitionBuilder.build](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
  - API Key鉴权：[ApiKeyAuthWebFilter.doFilter](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
  - 全局异常处理：[GlobalExceptionHandler.handleException](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
