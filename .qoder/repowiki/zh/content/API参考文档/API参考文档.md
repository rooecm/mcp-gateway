# API参考文档

<cite>
**本文档引用的文件**
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ConsoleAuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleAuthorizationController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [DashboardController.java](file://src/main/java/com/mcpgateway/management/controller/DashboardController.java)
- [LoginController.java](file://src/main/java/com/mcpgateway/management/controller/LoginController.java)
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [PolicyViolationException.java](file://src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [Client.java](file://src/main/java/com/mcpgateway/entity/Client.java)
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [ToolDefinitionBuilder.java](file://src/main/java/com/mcpgateway/mcp/converter/ToolDefinitionBuilder.java)
- [OpenApiToToolConverter.java](file://src/main/java/com/mcpgateway/mcp/converter/OpenApiToToolConverter.java)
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
本API参考文档面向MCP Gateway的开发者与集成方，覆盖以下范围：
- REST管理接口：工具、集合、授权、策略、API密钥、控制台页面等
- MCP协议API：连接处理、消息格式、事件类型与实时交互模式
- 认证与安全：API Key鉴权、策略评估、速率限制、IP白名单、时间窗口控制
- 错误处理与调试：统一异常、监控指标、日志与诊断建议
- 版本与兼容性：向后兼容说明与弃用迁移指引
- 客户端实现指南与最佳实践

## 项目结构
系统采用分层与领域驱动相结合的组织方式：
- 控制器层（management/controller, mcp/controller）：暴露REST与MCP协议端点
- 服务层（management/service）：业务编排与跨域协调
- 安全层（security/*）：过滤器、认证管理器、策略评估器
- 网关与上游（gateway/client）：HTTP与MCP上游调用封装
- 实体与仓储（entity, repository）：数据模型与持久化访问
- 配置（config, resources）：应用与安全、缓存、集群、R2DBC等配置

```mermaid
graph TB
subgraph "控制器"
MC["McpController"]
AC["ApiKeyController"]
AU["AuthorizationController"]
CC["CollectionController"]
PC["PolicyController"]
TC["ToolController"]
CAC["Console*Controllers"]
end
subgraph "服务层"
AMS["ApiKeyManagementService"]
AS["AuthorizationService"]
CMS["CollectionManagementService"]
PMS["PolicyManagementService"]
TMS["ToolManagementService"]
OIS["OpenApiImportService"]
end
subgraph "安全"
F["ApiKeyAuthWebFilter"]
AM["ApiKeyReactiveAuthenticationManager"]
RLP["RedisRateLimitPolicy"]
TWP["TimeWindowPolicy"]
IWP["IpWhitelistPolicy"]
SPE["ReactiveSecurityPolicyEvaluator"]
end
subgraph "网关与工具执行"
MUC["McpUpstreamClient"]
BHC["BackendHttpClient"]
TEH["ToolExecutionHandler"]
TRS["McpToolRegistrationService"]
HTH["HttpToolHandler"]
MNT["McpNativeToolHandler"]
end
subgraph "配置"
SEC["SecurityConfig"]
APP["application.yml"]
DEV["application-dev.yml"]
end
MC --> TEH
MC --> MUC
AC --> AMS
AU --> AS
CC --> CMS
PC --> PMS
TC --> TMS
CAC --> AMS
CAC --> AS
CAC --> CMS
CAC --> PMS
CAC --> TMS
AMS --> SPE
AS --> SPE
CMS --> SPE
PMS --> SPE
TMS --> SPE
TEH --> HTH
TEH --> MNT
TEH --> BHC
TEH --> MUC
F --> AM
AM --> AMS
SPE --> RLP
SPE --> TWP
SPE --> IWP
SEC --> F
SEC --> AM
APP --> SEC
DEV --> SEC
```

图表来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ConsoleAuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleAuthorizationController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

## 核心组件
- 认证与鉴权
  - API Key过滤器：从请求头提取并校验API Key，建立安全上下文
  - 响应式认证管理器：基于存储的API Key进行认证
  - 策略评估器：组合时间窗口、IP白名单、Redis限流等策略
- 管理接口
  - 工具、集合、授权、策略、API密钥的CRUD与导入能力
  - 控制台页面控制器用于渲染管理界面
- MCP协议网关
  - 连接处理、工具注册、工具执行调度
  - HTTP与原生MCP工具处理器
  - 上游MCP客户端与后端HTTP客户端

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpToolRegistrationService.java](file://src/main/java/com/mcpgateway/mcp/tool/McpToolRegistrationService.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

## 架构总览
下图展示从客户端到MCP上游的整体流程，包括认证、策略评估、工具执行与结果返回。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant AuthMgr as "ApiKeyReactiveAuthenticationManager"
participant PolicyEval as "ReactiveSecurityPolicyEvaluator"
participant Controller as "McpController"
participant Exec as "ToolExecutionHandler"
participant Upstream as "McpUpstreamClient"
participant Backend as "BackendHttpClient"
Client->>Filter : "携带API Key的请求"
Filter->>AuthMgr : "验证API Key"
AuthMgr-->>Filter : "认证成功/失败"
Filter->>PolicyEval : "策略评估(限流/白名单/时间窗口)"
PolicyEval-->>Filter : "通过/拒绝"
Filter->>Controller : "放行至控制器"
Controller->>Exec : "解析请求并选择工具处理器"
alt "HTTP工具"
Exec->>Backend : "转发为HTTP调用"
Backend-->>Exec : "返回结果"
else "原生MCP工具"
Exec->>Upstream : "转发为MCP调用"
Upstream-->>Exec : "返回结果"
end
Exec-->>Controller : "标准化结果"
Controller-->>Client : "响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

## 详细组件分析

### 管理接口（REST）
- 认证方法
  - 所有受保护的管理接口需携带API Key（通常通过请求头传递），由过滤器完成认证与策略评估
- 主要端点分组
  - API密钥管理：创建、查询、更新、删除、启用/禁用、权限绑定
  - 授权管理：客户端与工具/集合的授权映射
  - 集合管理：工具集合的CRUD与成员管理
  - 策略管理：安全策略的CRUD与生效状态
  - 工具管理：工具定义、参数映射、输出映射、导入OpenAPI
  - 控制台页面：登录、仪表盘、各管理页渲染
- 通用请求/响应模式
  - 成功响应：包含数据对象或分页列表
  - 错误响应：遵循全局异常处理器返回的统一结构
- 版本信息
  - 建议在URL路径中引入版本前缀（如/v1），并在配置中声明默认版本
- 速率限制
  - 通过策略评估器中的Redis限流策略对管理接口进行限流控制
- 常见用例
  - 批量导入工具：上传OpenAPI规范，自动转换为工具定义与映射
  - 动态授权：为客户端分配工具集合，按环境隔离策略

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ConsoleAuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleAuthorizationController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [DashboardController.java](file://src/main/java/com/mcpgateway/management/controller/DashboardController.java)
- [LoginController.java](file://src/main/java/com/mcpgateway/management/controller/LoginController.java)
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### MCP协议API
- 连接处理
  - 控制器负责接收MCP连接请求，建立会话上下文，并进行认证与策略评估
- 消息格式
  - 请求体包含工具标识、参数映射、上下文信息等；响应体包含执行结果、错误码与追踪ID
- 事件类型
  - 支持工具执行开始、完成、错误等事件推送（若使用长连接或SSE）
- 实时交互模式
  - 对于需要流式输出的场景，可通过服务器发送事件（SSE）或WebSocket通道返回增量结果
- 工具执行流程
  - 根据工具类型选择HTTP或原生MCP处理器，执行后统一封装为标准结果
- 示例
  - 提供典型工具调用的请求/响应样例（参见“附录”）

章节来源
- [McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
- [ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/handler/McpNativeToolHandler.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

### 安全与策略
- API Key认证
  - 过滤器从请求头提取API Key，交由认证管理器验证
- 策略评估
  - 时间窗口策略：在指定时间段内允许或拒绝访问
  - IP白名单策略：仅允许来自白名单IP的请求
  - Redis限流策略：基于滑动窗口或固定窗口的请求计数
- 安全上下文
  - 认证成功后将用户/客户端上下文注入，供后续策略与业务逻辑使用

```mermaid
flowchart TD
Start(["进入过滤器"]) --> ExtractKey["提取API Key"]
ExtractKey --> ValidateKey{"API Key有效?"}
ValidateKey --> |否| Reject["返回未认证错误"]
ValidateKey --> |是| EvaluatePolicies["依次评估策略"]
EvaluatePolicies --> TimeWindow["时间窗口检查"]
TimeWindow --> IpCheck["IP白名单检查"]
IpCheck --> RateLimit["Redis限流检查"]
RateLimit --> AllPass{"全部通过?"}
AllPass --> |否| Deny["返回策略拒绝错误"]
AllPass --> |是| Proceed["放行至控制器"]
Reject --> End(["结束"])
Deny --> End
Proceed --> End
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

### 数据模型与关系
- 实体概览
  - API密钥、客户端、工具、工具集合、授权、策略、参数映射、输出映射、调用日志
- 关系图
```mermaid
erDiagram
API_KEY {
uuid id PK
string key_value
boolean active
timestamp created_at
timestamp updated_at
}
CLIENT {
uuid id PK
string name
string description
timestamp created_at
timestamp updated_at
}
TOOL {
uuid id PK
string name
string type
text definition
timestamp created_at
timestamp updated_at
}
TOOL_HTTP {
uuid id PK
uuid tool_id FK
string url
string method
json headers
json body_template
}
TOOL_MCP_NATIVE {
uuid id PK
uuid tool_id FK
string endpoint
json schema
}
TOOL_COLLECTION {
uuid id PK
string name
text description
timestamp created_at
timestamp updated_at
}
CLIENT_TOOL_COLLECTION {
uuid client_id FK
uuid collection_id FK
}
SECURITY_POLICY {
uuid id PK
string name
enum type
json config
boolean enabled
timestamp created_at
timestamp updated_at
}
TOOL_PARAM_MAPPING {
uuid id PK
uuid tool_id FK
string param_name
string source_field
}
TOOL_OUTPUT_MAPPING {
uuid id PK
uuid tool_id FK
string output_field
string target_field
}
TOOL_INVOCATION_LOG {
uuid id PK
uuid tool_id FK
string client_id
string api_key_id
json request_payload
json response_payload
int status_code
timestamp invoked_at
}
API_KEY ||--o{ TOOL_INVOCATION_LOG : "used_by"
CLIENT ||--o{ TOOL_INVOCATION_LOG : "invokes"
TOOL ||--o{ TOOL_HTTP : "has_http_impl"
TOOL ||--o{ TOOL_MCP_NATIVE : "has_mcp_native_impl"
TOOL ||--o{ TOOL_PARAM_MAPPING : "maps_params"
TOOL ||--o{ TOOL_OUTPUT_MAPPING : "maps_outputs"
TOOL_COLLECTION ||--o{ CLIENT_TOOL_COLLECTION : "assigned_to_clients"
CLIENT ||--o{ CLIENT_TOOL_COLLECTION : "owns"
SECURITY_POLICY ||..|| API_KEY : "applies_to"
```

图表来源
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [Client.java](file://src/main/java/com/mcpgateway/entity/Client.java)
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)

章节来源
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [Client.java](file://src/main/java/com/mcpgateway/entity/Client.java)
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)

## 依赖关系分析
- 控制器与服务层解耦：控制器仅做路由与参数绑定，业务逻辑下沉至服务层
- 安全策略可插拔：策略评估器组合多个策略，便于扩展新的策略类型
- 工具执行多态：HTTP与原生MCP处理器通过统一接口执行，便于新增工具类型
- 外部依赖
  - Redis：用于会话注册、限流计数、共享传输
  - R2DBC：异步数据库访问
  - WebFlux：响应式HTTP栈

```mermaid
graph LR
Controllers["控制器层"] --> Services["服务层"]
Services --> Repositories["仓储层"]
Services --> Security["安全策略"]
Services --> Gateways["网关客户端"]
Gateways --> Upstreams["上游系统"]
Security --> Redis["Redis"]
Repositories --> DB["R2DBC数据库"]
```

图表来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [McpUpstreamClient.java](file://src/main/java/com/mcpgateway/gateway/client/McpUpstreamClient.java)
- [BackendHttpClient.java](file://src/main/java/com/mcpgateway/gateway/client/BackendHttpClient.java)

## 性能考虑
- 响应式栈：使用WebFlux与R2DBC提升并发处理能力
- 缓存策略：对热点工具定义与策略配置进行缓存，减少重复计算
- 限流与退避：结合Redis限流与熔断降级，避免雪崩
- 连接池：合理设置HTTP与MCP上游连接池大小与超时
- 批处理：批量导入与批量授权操作应分片执行，降低单次负载

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 统一异常处理
  - 全局异常处理器捕获各类业务异常，返回标准错误结构
- 常见异常类型
  - API Key无效、资源不存在、冲突、策略违反、参数校验失败
- 监控与诊断
  - 查看工具调用日志，定位失败原因
  - 检查策略评估结果与限流计数
  - 使用Actuator暴露健康与指标端点

```mermaid
classDiagram
class GlobalExceptionHandler {
+handleException(e) Response
}
class ApiKeyInvalidException {
+message : string
}
class ResourceNotFoundException {
+message : string
}
class ConflictException {
+message : string
}
class PolicyViolationException {
+message : string
}
class ValidationException {
+message : string
}
GlobalExceptionHandler --> ApiKeyInvalidException : "捕获"
GlobalExceptionHandler --> ResourceNotFoundException : "捕获"
GlobalExceptionHandler --> ConflictException : "捕获"
GlobalExceptionHandler --> PolicyViolationException : "捕获"
GlobalExceptionHandler --> ValidationException : "捕获"
```

图表来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [PolicyViolationException.java](file://src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [PolicyViolationException.java](file://src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)

## 结论
MCP Gateway通过统一的认证与策略体系，为工具与MCP协议提供了可扩展、高可用的接入能力。管理接口覆盖工具、集合、授权、策略与API密钥的全生命周期管理；MCP协议侧提供连接处理、消息格式与实时交互支持。建议在生产环境中启用限流、白名单与时间窗口策略，并结合监控与日志进行持续优化。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 客户端实现指南
- 认证
  - 在请求头中携带API Key，确保其处于激活状态且未被吊销
- 重试与退避
  - 对瞬时错误（如限流）实施指数退避重试
- 流式处理
  - 对于SSE或WebSocket场景，客户端需正确处理断线重连与心跳
- 参数映射
  - 严格遵循工具定义的参数映射与输出映射，避免字段缺失或类型不匹配

[本节为通用指导，不直接分析具体文件]

### 已弃用功能与迁移指南
- 版本前缀
  - 建议在URL路径中使用版本前缀（如/v1），并为旧版本提供过渡期
- 弃用通知
  - 在响应头中包含弃用提示与迁移时间线
- 向后兼容
  - 保持关键字段稳定，新增字段默认值明确，避免破坏现有客户端

[本节为通用指导，不直接分析具体文件]

### 协议特定示例（路径引用）
- MCP工具调用请求/响应样例
  - 参见：[McpController.java](file://src/main/java/com/mcpgateway/mcp/controller/McpController.java)
  - 参见：[ToolExecutionHandler.java](file://src/main/java/com/mcpgateway/mcp/tool/ToolExecutionHandler.java)
- 管理接口样例
  - API密钥创建与管理：[ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
  - 工具导入OpenAPI：[OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)

### 调试与监控
- Actuator端点
  - 健康检查、指标、线程与内存信息
- 日志
  - 工具调用日志记录请求/响应摘要与状态码
- 策略评估日志
  - 记录策略命中情况与限流计数

章节来源
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
