# HTTP工具处理器

<cite>
**本文引用的文件**   
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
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
本文件面向HTTP工具处理器，系统性阐述其在网关中的实现架构与运行机制。内容覆盖HTTP请求构建、参数映射、响应解析、错误处理、HTTP方法支持、请求头配置、URL模板与路径参数绑定、请求体序列化、响应体反序列化、连接池管理、超时与重试机制，并提供配置示例、调试技巧、性能优化建议与排障指南。读者无需深入源码即可理解整体流程与关键扩展点。

## 项目结构
HTTP工具处理器位于MCP工具执行链路中，由统一的工具执行入口分发到具体处理器，其中HTTP处理器负责将工具定义转换为实际的HTTP调用。相关实体用于持久化工具元数据（如HTTP地址、方法、参数映射、输出映射等），配置类提供WebClient与弹性策略的装配。

```mermaid
graph TB
subgraph "工具执行层"
TEH["ToolExecutionHandler<br/>统一入口"]
TH["HttpToolHandler<br/>HTTP处理器"]
TIF["ToolHandler<br/>接口"]
end
subgraph "客户端层"
BHC["BackendHttpClient<br/>后端HTTP客户端封装"]
MUC["McpUpstreamClient<br/>上游MCP客户端"]
end
subgraph "配置层"
WCC["WebClientConfig<br/>WebClient装配"]
RC["ResilienceConfig<br/>重试/熔断/限流"]
end
subgraph "模型层"
THO["ToolHttp<br/>HTTP工具定义"]
TPM["ToolParamMapping<br/>输入参数映射"]
TOM["ToolOutputMapping<br/>输出结果映射"]
end
TEH --> TH
TH --> BHC
TH --> MUC
TH --> WCC
TH --> RC
TH --> THO
TH --> TPM
TH --> TOM
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

## 核心组件
- 工具执行入口：负责根据工具类型路由到具体处理器，并协调上下文传递与结果封装。
- HTTP工具处理器：实现HTTP方法的请求构建、参数映射、URL模板解析、请求头注入、请求体序列化、响应解析与错误处理。
- 后端HTTP客户端：对底层HTTP库进行封装，暴露统一的异步调用能力。
- WebClient配置：集中装配连接池、超时、编解码器、拦截器等。
- 弹性策略配置：提供重试、熔断、限流等可观测性与稳定性保障。
- 工具模型：持久化工具的HTTP地址、方法、参数映射、输出映射等元数据。

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/ToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

## 架构总览
下图展示了从工具执行入口到HTTP调用的完整时序，包括参数映射、URL模板解析、请求构建、发送与响应解析的关键步骤。

```mermaid
sequenceDiagram
participant Client as "调用方"
participant TEH as "ToolExecutionHandler"
participant HTH as "HttpToolHandler"
participant BHC as "BackendHttpClient"
participant WC as "WebClient(由WebClientConfig装配)"
participant Up as "远端服务"
Client->>TEH : "触发工具执行"
TEH->>HTH : "路由到HTTP处理器"
HTH->>HTH : "解析工具定义与映射"
HTH->>HTH : "构建URL(模板+路径参数)"
HTH->>HTH : "组装请求头/查询参数"
HTH->>HTH : "序列化请求体(按内容类型)"
HTH->>BHC : "发起异步HTTP调用"
BHC->>WC : "通过WebClient发送请求"
WC-->>BHC : "返回响应流"
BHC-->>HTH : "透传响应"
HTH->>HTH : "解析响应体(按内容类型)"
HTH-->>TEH : "返回标准化结果"
TEH-->>Client : "返回最终结果"
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)

## 详细组件分析

### 组件一：HTTP工具处理器（HttpToolHandler）
职责
- 解析工具定义（ToolHttp）与映射（ToolParamMapping、ToolOutputMapping）。
- 构建HTTP请求：选择HTTP方法、拼接URL模板与路径参数、设置查询参数、注入请求头、序列化请求体。
- 发送请求并解析响应：根据响应内容类型反序列化为结构化对象或原始文本。
- 错误处理：区分网络异常、超时、业务错误码，统一包装为工具执行结果。

关键流程
- URL模板与路径参数：基于工具定义的URL模板，结合路径参数映射生成最终URL。
- 参数映射：将入参按名称/表达式映射到查询参数、路径参数、请求体字段。
- 请求头：支持固定头、动态头（来自上下文或鉴权信息）。
- 序列化/反序列化：依据Content-Type选择JSON或其他格式；支持自定义转换器扩展点。
- 错误处理：捕获异常并转换为标准错误结构，便于上层统一处理。

```mermaid
flowchart TD
Start(["进入处理器"]) --> LoadDef["加载工具定义与映射"]
LoadDef --> BuildUrl["构建URL(模板+路径参数)"]
BuildUrl --> MapParams["参数映射(查询/路径/体)"]
MapParams --> SetHeaders["设置请求头(固定/动态)"]
SetHeaders --> SerializeBody["序列化请求体(按内容类型)"]
SerializeBody --> SendReq["发送HTTP请求"]
SendReq --> ParseResp{"响应成功?"}
ParseResp --> |否| HandleErr["错误处理与转换"]
ParseResp --> |是| Deserialize["反序列化响应体"]
Deserialize --> Normalize["标准化结果"]
HandleErr --> End(["结束"])
Normalize --> End
```

图表来源
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

章节来源
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

### 组件二：工具执行入口（ToolExecutionHandler）
职责
- 根据工具类型分发到对应处理器（HTTP、原生MCP等）。
- 维护执行上下文（如鉴权信息、追踪ID）。
- 统一封装执行结果与异常。

交互关系
- 与HttpToolHandler协作完成HTTP工具的执行。
- 与McpUpstreamClient协作完成MCP原生工具的执行。

```mermaid
classDiagram
class ToolExecutionHandler {
+执行工具(上下文, 工具定义)
-路由到处理器()
-封装结果()
}
class HttpToolHandler {
+处理HTTP工具()
-构建请求()
-解析响应()
}
class McpUpstreamClient {
+调用上游MCP()
}
ToolExecutionHandler --> HttpToolHandler : "HTTP工具"
ToolExecutionHandler --> McpUpstreamClient : "MCP原生工具"
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)

### 组件三：后端HTTP客户端（BackendHttpClient）
职责
- 封装底层HTTP库调用，提供统一的异步API。
- 透传WebClient配置（连接池、超时、编解码器）。
- 可选集成重试/熔断策略（若由ResilienceConfig提供）。

```mermaid
classDiagram
class BackendHttpClient {
+post(url, headers, body)
+get(url, headers, params)
+put(url, headers, body)
+delete(url, headers)
-使用WebClient()
}
class WebClientConfig {
+装配WebClient()
+配置连接池()
+配置超时()
+配置编解码器()
}
BackendHttpClient --> WebClientConfig : "依赖"
```

图表来源
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)

章节来源
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)

### 组件四：弹性与稳定性（ResilienceConfig）
职责
- 提供重试、熔断、限流等策略配置。
- 与HTTP客户端集成，增强健壮性。

```mermaid
classDiagram
class ResilienceConfig {
+重试策略()
+熔断策略()
+限流策略()
}
class BackendHttpClient {
+调用()
}
ResilienceConfig <.. BackendHttpClient : "可选集成"
```

图表来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

章节来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

## 依赖关系分析
- 低耦合高内聚：HttpToolHandler专注于HTTP语义与映射逻辑；BackendHttpClient专注HTTP传输；WebClientConfig与ResilienceConfig提供横切关注点。
- 外部依赖：底层HTTP库（由WebClient装配）、可能的缓存/监控组件（可通过拦截器扩展）。
- 循环依赖检查：当前分层清晰，未见直接循环依赖。

```mermaid
graph LR
TEH["ToolExecutionHandler"] --> HTH["HttpToolHandler"]
HTH --> BHC["BackendHttpClient"]
BHC --> WCC["WebClientConfig"]
HTH --> RC["ResilienceConfig"]
HTH --> THO["ToolHttp"]
HTH --> TPM["ToolParamMapping"]
HTH --> TOM["ToolOutputMapping"]
```

图表来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

章节来源
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

## 性能考虑
- 连接池
  - 合理设置最大连接数、空闲连接回收时间，避免连接泄漏与频繁创建销毁。
  - 针对高并发场景，适当增大线程池与I/O线程规模。
- 超时配置
  - 区分连接超时、读取超时、写入超时，避免长尾请求阻塞资源。
  - 结合业务SLA设定合理的超时阈值。
- 序列化/反序列化
  - 优先使用高效的JSON编解码器；避免在热路径上重复创建对象。
  - 大响应体采用流式处理，减少内存占用。
- 重试与熔断
  - 仅对幂等请求启用重试；对非幂等请求谨慎使用。
  - 熔断阈值与冷却时间需结合下游容量与错误率动态调整。
- 缓存与去重
  - 对热点只读请求引入缓存层，降低下游压力。
  - 请求级去重避免重复计算。
- 监控与指标
  - 采集延迟分位、错误率、吞吐、连接池利用率等关键指标。
  - 结合分布式追踪定位慢调用链。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
常见问题与定位思路
- 4xx/5xx错误
  - 检查URL模板与路径参数是否正确拼接。
  - 核对请求头是否包含必要鉴权信息。
  - 确认请求体结构与目标服务契约一致。
- 超时与重试风暴
  - 检查超时配置是否过小；观察重试次数与退避策略。
  - 评估下游容量与错误率，必要时降级或熔断。
- 连接池耗尽
  - 监控连接池使用率与等待队列长度。
  - 排查未释放连接或长事务导致的连接占用。
- 序列化异常
  - 校验Content-Type与编解码器匹配。
  - 检查字段名与类型映射是否符合预期。
- 日志与追踪
  - 开启请求级日志（脱敏敏感信息）。
  - 使用TraceId贯穿上下游，快速定位问题节点。

章节来源
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [WebClientConfig.java](file://src/main/java/com/mcpgateway/config/WebClientConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

## 结论
HTTP工具处理器以清晰的层次划分与职责分离，实现了从工具定义到HTTP调用的端到端能力。通过参数映射、URL模板、请求头注入、序列化/反序列化与错误处理，提供了稳定且可扩展的HTTP工具执行框架。配合WebClient与弹性策略配置，可在高并发与不稳定网络环境下保持良好性能与可用性。建议在生产环境完善监控与告警，持续优化连接池与超时策略，确保系统稳健运行。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 配置要点清单
- WebClient
  - 连接池大小、空闲回收、线程模型。
  - 超时：连接、读取、写入。
  - 编解码器：默认JSON、字符集、压缩。
- 弹性策略
  - 重试：条件（幂等）、次数、退避策略。
  - 熔断：阈值、冷却时间、半开探测。
  - 限流：令牌桶/漏桶、全局与按服务维度。
- 工具定义
  - URL模板、HTTP方法、路径参数、查询参数。
  - 请求头：固定值与动态注入。
  - 请求体：字段映射与内容类型。
  - 输出映射：字段抽取与类型转换。

[本节为概念性说明，不直接分析具体文件]
