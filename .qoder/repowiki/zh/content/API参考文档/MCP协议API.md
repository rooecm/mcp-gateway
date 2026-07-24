# MCP协议API

<cite>
**本文引用的文件**
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [McpTransportRequestProcessor.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpTransportRequestProcessor.java)
- [SseSessionTransport.java](file://data-plane/src/main/java/com/mcpgateway/transport/SseSessionTransport.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [Tool.java](file://shared/src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://shared/src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://shared/src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolCollection.java](file://shared/src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ResilienceConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncMessage.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncMessage.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)
- [GlobalExceptionHandler.java](file://shared/src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ValidationException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [PolicyViolationException.java](file://shared/src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ConflictException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [ResourceNotFoundException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ApiKeyInvalidException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ApiKeyManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [AuthorizationService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [CollectionManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ApiKeyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [AuthorizationController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [application.yml](file://app/src/main/resources/application.yml)
- [V1__init_schema.sql](file://shared/src/main/resources/db/migration/V1__init_schema.sql)
</cite>

## 更新摘要
**变更内容**
- 重构了MCP操作结果类型系统，从通用处理方式迁移到密封接口模式
- 引入了具体的结果类型：McpPostResult、McpGetResult、McpDeleteResult等
- 提高了类型安全性和代码清晰度
- 这是一个破坏性API变更，需要客户端进行相应适配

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
本文件为 MCP 协议网关的 API 文档，聚焦于连接建立、消息格式、事件类型与实时交互模式；详细说明工具调用接口（请求参数、响应格式、错误处理与超时）；提供注册工具、执行工具与获取结果的完整示例；记录认证方式、会话管理与状态同步机制；并给出客户端实现指南（连接池配置、重试策略、错误恢复）、性能优化技巧、调试方法与监控指标。

**更新** 本次更新重点反映了MCP操作结果类型的重构，从通用处理方式迁移到密封接口模式，引入了具体的结果类型以提高类型安全性。

## 项目结构
本项目采用分层与领域驱动相结合的组织方式：
- 网关入口与控制层：transport 暴露 MCP 协议端点
- 工具执行与处理器：tool 负责工具发现、注册与执行
- 转换器：management.converter 将 OpenAPI 等外部定义转换为内部工具模型
- 实体与仓储：entity 与 repository 管理工具、集合、映射与元数据
- 安全与策略：security 提供基于 API Key 的认证与策略评估
- 集群与传输：session 和 sync 提供跨节点的工具同步与会话共享
- 管理面：management 提供工具、集合、授权、策略等的管理 API
- 配置：config 与安全、缓存、R2DBC、弹性与集群传输相关配置
- 资源：resources 包含应用配置与数据库迁移脚本

```mermaid
graph TB
subgraph "网关入口"
MC["McpController"]
end
subgraph "结果类型"
MPR["McpPostResult"]
MGR["McpGetResult"]
MDR["McpDeleteResult"]
end
subgraph "工具执行"
TEH["ToolExecutionHandler"]
TH["ToolHandler(接口)"]
HTH["HttpToolHandler"]
MTH["McpNativeToolHandler"]
end
subgraph "注册与转换"
TRS["McpToolRegistrationService"]
OTC["OpenApiToToolConverter"]
TDB["ToolDefinitionBuilder"]
end
subgraph "存储"
RepoT["ToolRepository"]
RepoTH["ToolHttpRepository"]
RepoTMN["ToolMcpNativeRepository"]
RepoTPM["ToolParamMappingRepository"]
RepoTOM["ToolOutputMappingRepository"]
RepoTC["ToolCollectionRepository"]
RepoCTC["ClientToolCollectionRepository"]
end
subgraph "安全"
SAF["ApiKeyAuthWebFilter"]
SAM["ApiKeyReactiveAuthenticationManager"]
SEC["SecurityConfig"]
end
subgraph "集群与传输"
CTC["ClusterTransportConfig"]
RSTP["RedisSharedTransportProvider"]
RSSR["RedisSessionRegistry"]
CTP["ClusterToolSyncPublisher"]
CTSL["ClusterToolSyncListener"]
end
subgraph "管理面"
TC["ToolController"]
AC["AuthorizationController"]
CC["CollectionController"]
PC["PolicyController"]
AKC["ApiKeyController"]
end
MC --> TEH
MC --> MPR
MC --> MGR
MC --> MDR
TEH --> TH
TH --> HTH
TH --> MTH
TRS --> OTC
TRS --> TDB
TRS --> RepoT
TRS --> RepoTH
TRS --> RepoTMN
TRS --> RepoTPM
TRS --> RepoTOM
TRS --> RepoTC
TRS --> RepoCTC
MC --> SAF
SAF --> SAM
SAM --> SEC
MC --> CTC
CTC --> RSTP
CTC --> RSSR
RSTP --> CTP
RSTP --> CTSL
TC --> TRS
AC --> TRS
CC --> TRS
PC --> TRS
AKC --> TRS
```

图表来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [ToolRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [AuthorizationController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ApiKeyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)

章节来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [ToolRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [AuthorizationController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ApiKeyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)

## 核心组件
- McpController：暴露 MCP 协议端点，负责路由到工具执行器与注册服务，现在使用具体的结果类型替代通用处理。
- **新增** 具体结果类型：McpPostResult、McpGetResult、McpDeleteResult等，提供类型安全的操作结果封装。
- ToolExecutionHandler：统一编排工具执行流程，包括参数校验、策略检查、调度具体处理器与结果封装。
- ToolHandler 接口及实现：抽象工具执行能力，HttpToolHandler 通过 HTTP 调用后端，McpNativeToolHandler 调用本地或上游 MCP 原生能力。
- McpToolRegistrationService：负责工具发现、注册、更新与生命周期管理，结合转换器生成工具定义。
- OpenApiToToolConverter / ToolDefinitionBuilder：将 OpenAPI 规范转换为内部工具模型与参数/输出映射。
- 实体与仓储：Tool、ToolHttp、ToolMcpNative、ToolParamMapping、ToolOutputMapping、ToolCollection 及其 Repository 用于持久化与查询。
- 安全组件：ApiKeyAuthWebFilter 与 ApiKeyReactiveAuthenticationManager 提供 API Key 认证；SecurityConfig 配置访问控制。
- 集群与传输：ClusterTransportConfig、RedisSharedTransportProvider、RedisSessionRegistry、ClusterToolSyncPublisher/Listener 提供跨节点工具同步与会话共享。
- 管理面控制器与服务：ToolController、AuthorizationController、CollectionController、PolicyController、ApiKeyController 及其 Service 提供工具、授权、集合、策略、API Key 的管理能力。

**更新** 核心组件中新增了具体的MCP操作结果类型，这些类型提供了更好的类型安全性和代码清晰度。

章节来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [Tool.java](file://shared/src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://shared/src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://shared/src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolCollection.java](file://shared/src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ToolRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [AuthorizationController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [CollectionController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ApiKeyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)

## 架构总览
下图展示了从客户端发起 MCP 工具调用到执行与返回的整体流程，包括认证、策略、工具注册、执行与集群同步，以及新的结果类型处理。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Gateway as "McpController"
participant Auth as "ApiKeyAuthWebFilter"
participant Exec as "ToolExecutionHandler"
participant Handler as "ToolHandler(实现)"
participant Reg as "McpToolRegistrationService"
participant Result as "具体结果类型"
participant Cluster as "ClusterToolSyncPublisher/Listener"
Client->>Gateway : "建立连接/发送工具调用"
Gateway->>Auth : "校验API Key与权限"
Auth-->>Gateway : "认证成功/失败"
Gateway->>Exec : "分发到执行器"
Exec->>Reg : "加载工具定义/参数映射"
Reg-->>Exec : "返回工具元数据"
Exec->>Handler : "选择处理器并执行"
Handler-->>Exec : "返回执行结果"
Exec->>Result : "封装为具体结果类型"
Result-->>Gateway : "返回结构化结果"
Gateway-->>Client : "返回结果/事件流"
Note over Exec,Cluster : "可选：触发集群内工具同步事件"
```

图表来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)

## 详细组件分析

### MCP操作结果类型重构
**新增** 本节介绍新的MCP操作结果类型系统，这是本次重构的核心变更。

- **目标**：从通用的结果处理方式迁移到密封接口模式，提高类型安全性和代码清晰度。
- **关键变更**：
  - 引入 `McpPostResult`：专门处理POST操作的HTTP结果
  - 引入 `McpGetResult`：专门处理GET操作的HTTP结果  
  - 引入 `McpDeleteResult`：专门处理DELETE操作的HTTP结果
  - 每个结果类型都包含特定的字段和验证逻辑
- **优势**：
  - 编译时类型检查，避免运行时类型转换错误
  - 更清晰的API语义，开发者能明确知道返回的数据结构
  - 更好的IDE支持和自动补全
  - 简化错误处理和边界情况处理

```mermaid
classDiagram
class McpPostResult {
+statusCode : int
+headers : Map~String, String~
+body : String
+timestamp : long
+validate()
}
class McpGetResult {
+statusCode : int
+headers : Map~String, String~
+body : String
+contentType : String
+timestamp : long
+validate()
}
class McpDeleteResult {
+statusCode : int
+headers : Map~String, String~
+message : String
+timestamp : long
+validate()
}
class McpTransportRequestProcessor {
+processPostRequest()
+processGetRequest()
+processDeleteRequest()
}
McpTransportRequestProcessor --> McpPostResult : "创建"
McpTransportRequestProcessor --> McpGetResult : "创建"
McpTransportRequestProcessor --> McpDeleteResult : "创建"
```

图表来源
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [McpTransportRequestProcessor.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpTransportRequestProcessor.java)

章节来源
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [McpTransportRequestProcessor.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpTransportRequestProcessor.java)

### 工具注册与发现
- 目标：将外部工具（如 OpenAPI 定义的 HTTP 工具或 MCP 原生工具）注册到网关，供客户端发现与调用。
- 关键路径：
  - 管理面创建/导入工具：ToolController 接收请求，委托 ToolManagementService 进行持久化与转换。
  - 转换与构建：OpenApiToToolConverter 解析 OpenAPI，ToolDefinitionBuilder 生成工具定义与参数/输出映射。
  - 注册服务：McpToolRegistrationService 维护工具清单、版本与可见性，并与集合关联。
  - 存储：Tool、ToolHttp、ToolMcpNative、ToolParamMapping、ToolOutputMapping、ToolCollection 及其 Repository 完成持久化。

```mermaid
classDiagram
class Tool {
+id
+name
+description
+collectionId
+status
}
class ToolHttp {
+toolId
+url
+method
+headers
+timeoutMs
}
class ToolMcpNative {
+toolId
+nativeType
+config
}
class ToolParamMapping {
+toolId
+paramName
+source
+transform
}
class ToolOutputMapping {
+toolId
+field
+target
+transform
}
class ToolCollection {
+id
+name
+clientIds
}
class McpToolRegistrationService
class OpenApiToToolConverter
class ToolDefinitionBuilder
class ToolRepository
class ToolHttpRepository
class ToolMcpNativeRepository
class ToolParamMappingRepository
class ToolOutputMappingRepository
class ToolCollectionRepository
McpToolRegistrationService --> ToolRepository : "读写工具"
McpToolRegistrationService --> ToolHttpRepository : "读写HTTP工具"
McpToolRegistrationService --> ToolMcpNativeRepository : "读写原生工具"
McpToolRegistrationService --> ToolParamMappingRepository : "读写参数映射"
McpToolRegistrationService --> ToolOutputMappingRepository : "读写输出映射"
McpToolRegistrationService --> ToolCollectionRepository : "读写集合"
McpToolRegistrationService --> OpenApiToToolConverter : "使用"
McpToolRegistrationService --> ToolDefinitionBuilder : "使用"
Tool --> ToolCollection : "属于"
ToolHttp --> Tool : "扩展"
ToolMcpNative --> Tool : "扩展"
ToolParamMapping --> Tool : "关联"
ToolOutputMapping --> Tool : "关联"
```

图表来源
- [Tool.java](file://shared/src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://shared/src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://shared/src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolCollection.java](file://shared/src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [ToolRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

章节来源
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [Tool.java](file://shared/src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://shared/src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://shared/src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolCollection.java](file://shared/src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ToolRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ToolCollectionRepository.java](file://shared/src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

### 工具执行流程
- 目标：根据工具名称与参数，选择合适的处理器执行，并返回结构化结果。
- 关键路径：
  - McpController 接收请求并路由至 ToolExecutionHandler。
  - ToolExecutionHandler 加载工具定义、校验参数、执行策略、选择处理器（HTTP 或 MCP 原生）。
  - HttpToolHandler 通过 HTTP 调用后端；McpNativeToolHandler 调用本地或上游 MCP 能力。
  - 结果经输出映射后返回给客户端，现在使用具体的结果类型进行封装。

```mermaid
flowchart TD
Start(["进入执行器"]) --> LoadDef["加载工具定义与映射"]
LoadDef --> ValidateParams["校验请求参数"]
ValidateParams --> ParamsValid{"参数有效?"}
ParamsValid --> |否| ReturnError["返回参数错误"]
ParamsValid --> |是| CheckPolicy["策略评估(限流/白名单/时间窗)"]
CheckPolicy --> PolicyOk{"策略通过?"}
PolicyOk --> |否| ReturnPolicyErr["返回策略拒绝"]
PolicyOk --> |是| SelectHandler["选择处理器(HTTP/原生)"]
SelectHandler --> Execute["执行工具调用"]
Execute --> MapOutput["输出映射与格式化"]
MapOutput --> CreateResult["创建具体结果类型"]
CreateResult --> ReturnResult["返回结果"]
ReturnError --> End(["结束"])
ReturnPolicyErr --> End
ReturnResult --> End
```

图表来源
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)

章节来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)

### 认证与会话管理
- 认证方式：基于 API Key 的请求头认证，由 ApiKeyAuthWebFilter 拦截并交由 ApiKeyReactiveAuthenticationManager 验证。
- 会话管理：RedisSessionRegistry 提供跨节点的会话注册与查找；RedisSharedTransportProvider 作为共享传输提供者支撑集群通信。
- 安全配置：SecurityConfig 定义受保护路径与放行规则。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Manager as "ApiKeyReactiveAuthenticationManager"
participant Session as "RedisSessionRegistry"
participant Transport as "RedisSharedTransportProvider"
Client->>Filter : "携带API Key的请求"
Filter->>Manager : "验证API Key"
Manager-->>Filter : "认证成功/失败"
Filter->>Session : "注册/更新会话信息"
Session-->>Filter : "会话ID/元数据"
Filter->>Transport : "初始化共享传输上下文"
Transport-->>Filter : "传输通道就绪"
Filter-->>Client : "继续后续处理"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

### 集群与状态同步
- 目标：在多实例部署下保持工具定义与会话状态一致。
- 关键组件：
  - ClusterTransportConfig：配置集群传输行为。
  - RedisSharedTransportProvider：基于 Redis 的共享传输提供者。
  - RedisSessionRegistry：会话注册中心。
  - ClusterToolSyncPublisher/Listener：发布/订阅工具同步事件，确保各节点工具清单一致。

```mermaid
graph TB
NodeA["节点A"] --> Pub["ClusterToolSyncPublisher"]
NodeB["节点B"] --> Sub["ClusterToolSyncListener"]
Pub --> Redis["Redis(消息总线)"]
Sub --> Redis
Redis --> Sync["工具定义/状态同步"]
```

图表来源
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)

章节来源
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)

### 管理面 API（工具、集合、授权、策略、API Key）
- 工具管理：ToolController 提供工具的增删改查与导入（OpenAPI），配合 ToolManagementService 完成业务逻辑。
- 集合管理：CollectionController 管理工具集合与客户端绑定。
- 授权管理：AuthorizationController 管理访问授权与策略。
- 策略管理：PolicyController 管理限流、IP 白名单、时间窗等策略。
- API Key 管理：ApiKeyController 提供 API Key 的创建、启用/禁用与审计。

章节来源
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [CollectionController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [AuthorizationController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [AuthorizationService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [PolicyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [PolicyManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ApiKeyController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)

## 依赖关系分析
- 组件耦合：
  - McpController 依赖安全过滤器与执行器，低耦合于具体处理器，现在也依赖具体的结果类型。
  - ToolExecutionHandler 聚合注册服务与处理器，职责清晰。
  - 注册服务依赖多个仓储与转换器，形成"装配层"。
- 外部依赖：
  - Redis 用于会话与集群同步。
  - 数据库用于工具、集合、映射与审计数据的持久化。
- 潜在循环依赖：
  - 注册服务与转换器之间为单向依赖，避免循环。
  - 处理器与执行器之间通过接口解耦，降低耦合度。
  - 结果类型与处理器之间为单向依赖，确保类型安全。

```mermaid
graph LR
MC["McpController"] --> TEH["ToolExecutionHandler"]
MC --> MPR["McpPostResult"]
MC --> MGR["McpGetResult"]
MC --> MDR["McpDeleteResult"]
TEH --> THI["ToolHandler(接口)"]
THI --> HTH["HttpToolHandler"]
THI --> MTH["McpNativeToolHandler"]
TEH --> TRS["McpToolRegistrationService"]
TRS --> OTC["OpenApiToToolConverter"]
TRS --> TDB["ToolDefinitionBuilder"]
TRS --> Repos["多个Repository"]
MC --> SAF["ApiKeyAuthWebFilter"]
SAF --> SAM["ApiKeyReactiveAuthenticationManager"]
MC --> CTC["ClusterTransportConfig"]
CTC --> RSTP["RedisSharedTransportProvider"]
RSTP --> RSSR["RedisSessionRegistry"]
```

图表来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)

章节来源
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/ToolHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [McpNativeToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/McpNativeToolHandler.java)
- [McpToolRegistrationService.java](file://data-plane/src/main/java/com/mcpgateway/tool/McpToolRegistrationService.java)
- [OpenApiToToolConverter.java](file://control-plane/src/main/java/com/mcpgateway/management/converter/OpenApiToToolConverter.java)
- [ToolDefinitionBuilder.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolDefinitionBuilder.java)
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ClusterTransportConfig.java](file://data-plane/src/main/java/com/mcpgateway/config/ClusterTransportConfig.java)
- [RedisSharedTransportProvider.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://data-plane/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)

## 性能考虑
- 连接池与并发：
  - 合理配置 HTTP 客户端连接池大小与复用策略，减少握手开销。
  - 对长耗时工具调用启用异步与背压，避免阻塞主线程。
- 超时与重试：
  - 为每个工具设置合理的超时阈值，避免雪崩。
  - 对幂等工具启用指数退避重试，非幂等工具谨慎重试。
- 缓存与预取：
  - 工具定义与映射可短期缓存，减少频繁查询仓储。
  - 热点参数结果可缓存，注意失效策略。
- 集群同步：
  - 工具变更批量发布，合并小粒度事件，降低 Redis 压力。
- 监控与观测：
  - 暴露关键指标：QPS、延迟分布、错误率、重试次数、超时次数、策略拒绝数。
  - 链路追踪贯穿认证、策略、执行与后端调用。
- **新增** 结果类型优化：
  - 具体结果类型减少了运行时类型检查开销。
  - 编译时验证避免了不必要的对象转换。
  - 内存占用更优，因为每个类型只包含必要的字段。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见异常与处理：
  - 参数校验失败：返回明确的字段级错误信息，便于客户端修正。
  - 策略拒绝：返回策略类型与原因，便于客户端调整配额或白名单。
  - 资源不存在：返回清晰的资源标识与提示。
  - API Key 无效：返回鉴权失败与修复建议。
- 全局异常处理：
  - GlobalExceptionHandler 统一捕获并标准化响应体，保证客户端一致性。
- 定位问题：
  - 查看工具执行日志与策略评估日志。
  - 检查 Redis 会话与集群同步事件是否成功投递。
  - 核对工具定义与映射是否正确。
- **新增** 结果类型相关问题：
  - 如果客户端收到类型不匹配错误，检查是否使用了正确的结果类型。
  - 验证结果类型中的必填字段是否都已正确设置。
  - 检查序列化/反序列化过程中是否有类型转换问题。

章节来源
- [GlobalExceptionHandler.java](file://shared/src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ValidationException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [PolicyViolationException.java](file://shared/src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ResourceNotFoundException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ApiKeyInvalidException.java](file://shared/src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)

## 结论
本 API 文档围绕 MCP 协议的连接、消息、事件与工具调用展开，提供了从注册、执行到集群同步的完整视图。通过 API Key 认证与会话共享，系统具备高可用与可扩展能力。**本次重构引入的具体结果类型进一步提升了系统的类型安全性和代码质量**。建议在客户端侧实现稳健的重试与错误恢复，并在服务端开启完善的监控与观测，以保障稳定性与性能。

**重要提醒**：由于这是一个破坏性API变更，所有现有客户端都需要进行相应的适配工作，以支持新的结果类型系统。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 连接建立与认证
- 客户端需在请求头中携带 API Key，网关在过滤器阶段完成认证与会话注册。
- 未通过认证的请求将被拒绝，并返回统一的鉴权错误。

章节来源
- [ApiKeyAuthWebFilter.java](file://data-plane/src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://data-plane/src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://control-plane/src/main/java/com/mcpgateway/config/SecurityConfig.java)

### 消息格式与事件类型
- 工具调用消息需包含工具名、参数映射与可选的会话上下文。
- 事件类型包括工具执行开始、进行中、完成与失败，支持流式返回。
- 集群同步事件用于工具定义变更与状态传播。
- **新增** 结果消息格式：现在使用具体的结果类型（McpPostResult、McpGetResult、McpDeleteResult）替代通用格式。

章节来源
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ClusterToolSyncPublisher.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://data-plane/src/main/java/com/mcpgateway/sync/ClusterToolSyncListener.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)

### 工具调用接口说明
- 请求参数：
  - 工具名：必填，唯一标识。
  - 参数映射：按 ToolParamMapping 定义传入。
  - 会话上下文：可选，用于跨请求状态。
- 响应格式：
  - 成功：现在使用具体的结果类型（McpPostResult、McpGetResult、McpDeleteResult）返回结构化数据。
  - 失败：标准错误体，包含错误码与描述。
- 错误处理：
  - 参数错误、策略拒绝、资源不存在、API Key 无效等均有明确错误码。
- 超时机制：
  - 工具级超时由 ToolHttp.timeoutMs 或默认策略决定。
- **新增** 结果类型选择：
  - POST操作返回McpPostResult
  - GET操作返回McpGetResult  
  - DELETE操作返回McpDeleteResult

章节来源
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [HttpToolHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/handler/HttpToolHandler.java)
- [ToolParamMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [GlobalExceptionHandler.java](file://shared/src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)

### 完整示例（步骤指引）
- 注册工具：
  - 通过管理面 API 创建工具与映射，或使用 OpenAPI 导入。
  - 参考：ToolController 与 ToolManagementService。
- 执行工具：
  - 通过 MCP 协议端点发送工具调用，携带 API Key 与参数映射。
  - 参考：McpController 与 ToolExecutionHandler。
- 获取结果：
  - 等待响应或订阅事件流，现在需要根据操作类型解析对应的结果类型。
  - POST操作：解析McpPostResult
  - GET操作：解析McpGetResult
  - DELETE操作：解析McpDeleteResult
  - 参考：具体结果类型与全局异常处理。

章节来源
- [ToolController.java](file://control-plane/src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://control-plane/src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [McpController.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpController.java)
- [ToolExecutionHandler.java](file://data-plane/src/main/java/com/mcpgateway/tool/ToolExecutionHandler.java)
- [ToolOutputMapping.java](file://shared/src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [GlobalExceptionHandler.java](file://shared/src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [McpPostResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpPostResult.java)
- [McpGetResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpGetResult.java)
- [McpDeleteResult.java](file://data-plane/src/main/java/com/mcpgateway/transport/McpDeleteResult.java)

### 客户端实现指南
- 连接池配置：
  - 根据 QPS 与后端容量设置连接池大小与空闲回收策略。
- 重试策略：
  - 仅对幂等工具启用重试，采用指数退避与最大重试次数限制。
- 错误恢复：
  - 区分可重试与不可重试错误，记录诊断信息并上报监控。
- 会话管理：
  - 维护会话 ID 与上下文，必要时刷新令牌与会话。
- **新增** 结果类型适配：
  - 根据HTTP方法选择正确的结果类型进行解析。
  - 利用编译时类型检查避免运行时错误。
  - 更新错误处理逻辑以适配新的结果结构。

[本节为通用指导，不直接分析具体文件]

### 数据库与迁移
- 初始 schema 与种子数据位于 resources/db/migration。
- 表结构与字段定义请参考 V1__init_schema.sql 与 V2__seed_data.sql。

章节来源
- [V1__init_schema.sql](file://shared/src/main/resources/db/migration/V1__init_schema.sql)

### 应用配置
- 应用主配置位于 application.yml，包含端口、数据库、Redis 与监控等基础配置。

章节来源
- [application.yml](file://app/src/main/resources/application.yml)