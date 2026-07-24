# 管理REST API

<cite>
**本文引用的文件**   
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [ConsoleAuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleAuthorizationController.java)
- [DashboardController.java](file://src/main/java/com/mcpgateway/management/controller/DashboardController.java)
- [LoginController.java](file://src/main/java/com/mcpgateway/management/controller/LoginController.java)
- [CsrfTokenModelAdvice.java](file://src/main/java/com/mcpgateway/management/controller/CsrfTokenModelAdvice.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [OpenApiImportRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/OpenApiImportRequestDto.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖分析](#依赖分析)
7. [性能考虑](#性能考虑)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本文件为 MCP 网关的管理 REST API 参考文档，覆盖工具管理、API 密钥管理、安全策略配置、集合管理等管理端点。文档包含：
- HTTP 方法与 URL 模式
- 请求与响应数据模型
- 认证与授权要求
- 数据验证规则、权限与速率限制
- 错误码说明
- Swagger/OpenAPI 集成与交互式测试指引

## 项目结构
管理功能位于 management 包下，采用“控制器-服务-仓储”分层结构；DTO 用于请求/响应建模；异常统一由全局处理器处理；安全策略通过策略评估器与限流策略实现。

```mermaid
graph TB
subgraph "管理层"
AC["ApiKeyController"]
CC["CollectionController"]
PC["PolicyController"]
TC["ToolController"]
OIC["OpenApiImportController"]
AZC["AuthorizationController"]
DSC["DashboardController"]
LC["LoginController"]
end
subgraph "服务层"
AMS["ApiKeyManagementService"]
CMS["CollectionManagementService"]
PMS["PolicyManagementService"]
TMS["ToolManagementService"]
OIS["OpenApiImportService"]
ASV["AuthorizationService"]
end
subgraph "安全与异常"
SEC["SecurityConfig"]
GHE["GlobalExceptionHandler"]
RLP["RedisRateLimitPolicy"]
SPE["ReactiveSecurityPolicyEvaluator"]
end
AC --> AMS
CC --> CMS
PC --> PMS
TC --> TMS
OIC --> OIS
AZC --> ASV
AC -.-> SEC
CC -.-> SEC
PC -.-> SEC
TC -.-> SEC
OIC -.-> SEC
AZC -.-> SEC
GHE --> AC
GHE --> CC
GHE --> PC
GHE --> TC
GHE --> OIC
GHE --> AZC
RLP --> SPE
```

图表来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 核心组件
- 控制器层：暴露管理 REST 接口，负责路由、参数校验与返回 DTO。
- 服务层：封装业务逻辑，协调仓储与外部系统。
- DTO：定义请求/响应结构与字段约束。
- 安全与策略：基于 Spring Security 的认证与策略评估（含 IP 白名单、时间窗口、Redis 限流等）。
- 异常处理：统一错误响应格式与状态码映射。

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)

## 架构总览
管理 API 的请求流程：客户端 -> 控制器 -> 服务层 -> 仓储/外部系统 -> 统一异常处理 -> 响应。安全策略在过滤器链中执行，包括 API Key 认证与策略评估（限流、IP 白名单、时间窗口等）。

```mermaid
sequenceDiagram
participant C as "客户端"
participant S as "Spring Security 过滤器链"
participant Ctrl as "管理控制器"
participant Svc as "管理服务"
participant Repo as "仓储/外部系统"
participant Ex as "全局异常处理器"
C->>S : "携带 API Key 发起请求"
S-->>Ctrl : "鉴权通过后进入控制器"
Ctrl->>Svc : "调用业务方法"
Svc->>Repo : "读写数据或调用外部能力"
Repo-->>Svc : "返回结果"
Svc-->>Ctrl : "返回 DTO"
Ctrl-->>C : "HTTP 响应"
Note over S,Ex : "若发生异常，统一转换为标准错误响应"
```

图表来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 详细组件分析

### API 密钥管理 API
- 基础路径：/api/v1/apikeys
- 认证：需要有效的 API Key（Header 方式）
- 权限：管理员角色
- 速率限制：默认按 IP 与 Key 维度限流（可配置）

主要端点
- 创建 API Key
  - POST /api/v1/apikeys
  - 请求体：ApiKeyCreateRequestDto
  - 响应：ApiKeyDto
  - 错误：冲突（重复）、校验失败、未授权
- 查询列表
  - GET /api/v1/apikeys
  - 查询参数：分页、过滤
  - 响应：ApiKeyDto 列表
- 获取详情
  - GET /api/v1/apikeys/{id}
  - 响应：ApiKeyDto
- 更新
  - PUT /api/v1/apikeys/{id}
  - 请求体：ApiKeyCreateRequestDto（部分字段）
  - 响应：ApiKeyDto
- 删除
  - DELETE /api/v1/apikeys/{id}
  - 响应：空体或成功标记
- 批量操作
  - POST /api/v1/apikeys/batch
  - 请求体：批量指令数组
  - 响应：批量结果

请求示例（JSON）
- 创建
  {
    "name": "示例Key",
    "description": "用于测试",
    "expiresAt": "2025-12-31T23:59:59Z",
    "enabled": true
  }
- 批量
  {
    "operations": [
      {"type":"enable","ids":["id1","id2"]},
      {"type":"disable","ids":["id3"]}
    ]
  }

响应示例（JSON）
{
  "id": "uuid",
  "name": "示例Key",
  "description": "用于测试",
  "enabled": true,
  "createdAt": "2025-01-01T00:00:00Z",
  "expiresAt": "2025-12-31T23:59:59Z"
}

错误码
- 400 校验失败
- 401 未认证或 API Key 无效
- 403 无权限
- 404 资源不存在
- 409 冲突（如名称重复）
- 429 速率限制
- 500 服务器内部错误

数据验证规则
- name 必填、长度范围、唯一性
- expiresAt 必须晚于当前时间
- enabled 布尔值

权限要求
- 仅管理员可访问

速率限制
- 默认：每 IP 每分钟 N 次；Key 维度独立计数

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 集合管理 API
- 基础路径：/api/v1/collections
- 认证：API Key
- 权限：管理员

主要端点
- 创建集合
  - POST /api/v1/collections
  - 请求体：CollectionCreateRequestDto
  - 响应：CollectionDto
- 查询列表
  - GET /api/v1/collections
  - 查询参数：分页、过滤
  - 响应：CollectionDto 列表
- 获取详情
  - GET /api/v1/collections/{id}
  - 响应：CollectionDto
- 更新
  - PUT /api/v1/collections/{id}
  - 请求体：CollectionCreateRequestDto（部分字段）
  - 响应：CollectionDto
- 删除
  - DELETE /api/v1/collections/{id}
  - 响应：空体或成功标记
- 批量操作
  - POST /api/v1/collections/batch
  - 请求体：批量指令数组
  - 响应：批量结果

请求示例（JSON）
{
  "name": "工具集合A",
  "description": "描述信息",
  "toolIds": ["tool-id-1","tool-id-2"],
  "enabled": true
}

响应示例（JSON）
{
  "id": "uuid",
  "name": "工具集合A",
  "description": "描述信息",
  "enabled": true,
  "createdAt": "2025-01-01T00:00:00Z"
}

错误码与验证规则
- 同 API 密钥管理 API
- name 必填、唯一性
- toolIds 去重且存在性校验

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### 安全策略配置 API
- 基础路径：/api/v1/policies
- 认证：API Key
- 权限：管理员

主要端点
- 创建策略
  - POST /api/v1/policies
  - 请求体：PolicyCreateRequestDto
  - 响应：PolicyDto
- 查询列表
  - GET /api/v1/policies
  - 响应：PolicyDto 列表
- 获取详情
  - GET /api/v1/policies/{id}
  - 响应：PolicyDto
- 更新
  - PUT /api/v1/policies/{id}
  - 请求体：PolicyCreateRequestDto（部分字段）
  - 响应：PolicyDto
- 删除
  - DELETE /api/v1/policies/{id}
  - 响应：空体或成功标记
- 批量操作
  - POST /api/v1/policies/batch
  - 请求体：批量指令数组
  - 响应：批量结果

请求示例（JSON）
{
  "name": "IP白名单策略",
  "type": "ip_whitelist",
  "config": {
    "allowedIps": ["10.0.0.0/8"]
  },
  "enabled": true
}

响应示例（JSON）
{
  "id": "uuid",
  "name": "IP白名单策略",
  "type": "ip_whitelist",
  "enabled": true,
  "createdAt": "2025-01-01T00:00:00Z"
}

错误码与验证规则
- type 必须在支持列表中
- config 根据类型进行差异化校验
- name 必填、唯一性

章节来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### 工具管理 API
- 基础路径：/api/v1/tools
- 认证：API Key
- 权限：管理员

主要端点
- 创建工具
  - POST /api/v1/tools
  - 请求体：ToolCreateRequestDto
  - 响应：ToolDto
- 查询列表
  - GET /api/v1/tools
  - 查询参数：分页、过滤
  - 响应：ToolDto 列表
- 获取详情
  - GET /api/v1/tools/{id}
  - 响应：ToolDto
- 更新
  - PUT /api/v1/tools/{id}
  - 请求体：ToolCreateRequestDto（部分字段）
  - 响应：ToolDto
- 删除
  - DELETE /api/v1/tools/{id}
  - 响应：空体或成功标记
- 批量操作
  - POST /api/v1/tools/batch
  - 请求体：批量指令数组
  - 响应：批量结果

请求示例（JSON）
{
  "name": "查询天气",
  "description": "根据城市查询天气",
  "type": "http",
  "enabled": true,
  "collectionIds": ["col-id-1"]
}

响应示例（JSON）
{
  "id": "uuid",
  "name": "查询天气",
  "description": "根据城市查询天气",
  "type": "http",
  "enabled": true,
  "createdAt": "2025-01-01T00:00:00Z"
}

错误码与验证规则
- name 必填、唯一性
- type 必须在支持列表中
- collectionIds 存在性校验

章节来源
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### OpenAPI 导入 API
- 基础路径：/api/v1/openapi/import
- 认证：API Key
- 权限：管理员

主要端点
- 导入 OpenAPI 规范
  - POST /api/v1/openapi/import
  - 请求体：OpenApiImportRequestDto
  - 响应：导入结果摘要
- 批量导入
  - POST /api/v1/openapi/import/batch
  - 请求体：多个导入任务
  - 响应：批量结果

请求示例（JSON）
{
  "url": "https://example.com/openapi.json",
  "targetCollectionId": "col-id-1",
  "dryRun": false
}

响应示例（JSON）
{
  "importedCount": 5,
  "skippedCount": 1,
  "errors": []
}

错误码与验证规则
- url 必填且可达
- targetCollectionId 存在性校验
- dryRun 布尔值

章节来源
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [OpenApiImportRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/OpenApiImportRequestDto.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### 授权管理 API
- 基础路径：/api/v1/authorizations
- 认证：API Key
- 权限：管理员

主要端点
- 创建授权
  - POST /api/v1/authorizations
  - 请求体：AuthorizationCreateRequestDto
  - 响应：AuthorizationDto
- 查询列表
  - GET /api/v1/authorizations
  - 响应：AuthorizationDto 列表
- 获取详情
  - GET /api/v1/authorizations/{id}
  - 响应：AuthorizationDto
- 更新
  - PUT /api/v1/authorizations/{id}
  - 请求体：AuthorizationCreateRequestDto（部分字段）
  - 响应：AuthorizationDto
- 删除
  - DELETE /api/v1/authorizations/{id}
  - 响应：空体或成功标记
- 批量操作
  - POST /api/v1/authorizations/batch
  - 请求体：批量指令数组
  - 响应：批量结果

请求示例（JSON）
{
  "clientId": "client-1",
  "toolIds": ["tool-a","tool-b"],
  "policyIds": ["pol-1"],
  "enabled": true
}

响应示例（JSON）
{
  "id": "uuid",
  "clientId": "client-1",
  "enabled": true,
  "createdAt": "2025-01-01T00:00:00Z"
}

错误码与验证规则
- clientId 存在性校验
- toolIds、policyIds 存在性校验
- enabled 布尔值

章节来源
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### 控制台与管理页面辅助 API
- 登录与会话
  - LoginController 提供登录相关页面与 CSRF Token 注入
- 仪表盘
  - DashboardController 提供管理仪表盘页面
- CSRF 支持
  - CsrfTokenModelAdvice 为模板渲染注入 CSRF Token

章节来源
- [LoginController.java](file://src/main/java/com/mcpgateway/management/controller/LoginController.java)
- [DashboardController.java](file://src/main/java/com/mcpgateway/management/controller/DashboardController.java)
- [CsrfTokenModelAdvice.java](file://src/main/java/com/mcpgateway/management/controller/CsrfTokenModelAdvice.java)

### 控制台专用控制器（可选）
以下控制器面向控制台界面使用，通常不对外部系统开放：
- ConsoleApiKeyController
- ConsoleCollectionController
- ConsolePolicyController
- ConsoleToolController
- ConsoleAuthorizationController

章节来源
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ConsoleAuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleAuthorizationController.java)

## 依赖分析
- 控制器与服务解耦：控制器仅做路由与参数绑定，服务承载业务。
- 安全策略与限流：SecurityConfig 配置过滤器链，策略评估器与 Redis 限流策略协同工作。
- 异常统一：GlobalExceptionHandler 将业务异常转换为标准 JSON 错误响应。

```mermaid
classDiagram
class ApiKeyController
class CollectionController
class PolicyController
class ToolController
class OpenApiImportController
class AuthorizationController
class ApiKeyManagementService
class CollectionManagementService
class PolicyManagementService
class ToolManagementService
class OpenApiImportService
class AuthorizationService
class SecurityConfig
class GlobalExceptionHandler
class ReactiveSecurityPolicyEvaluator
class RedisRateLimitPolicy
ApiKeyController --> ApiKeyManagementService
CollectionController --> CollectionManagementService
PolicyController --> PolicyManagementService
ToolController --> ToolManagementService
OpenApiImportController --> OpenApiImportService
AuthorizationController --> AuthorizationService
SecurityConfig <.. ApiKeyController
SecurityConfig <.. CollectionController
SecurityConfig <.. PolicyController
SecurityConfig <.. ToolController
SecurityConfig <.. OpenApiImportController
SecurityConfig <.. AuthorizationController
GlobalExceptionHandler <.. ApiKeyController
GlobalExceptionHandler <.. CollectionController
GlobalExceptionHandler <.. PolicyController
GlobalExceptionHandler <.. ToolController
GlobalExceptionHandler <.. OpenApiImportController
GlobalExceptionHandler <.. AuthorizationController
ReactiveSecurityPolicyEvaluator --> RedisRateLimitPolicy
```

图表来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [OpenApiImportController.java](file://src/main/java/com/mcpgateway/management/controller/OpenApiImportController.java)
- [AuthorizationController.java](file://src/main/java/com/mcpgateway/management/controller/AuthorizationController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [OpenApiImportService.java](file://src/main/java/com/mcpgateway/management/service/OpenApiImportService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 性能考虑
- 批量操作优先：减少网络往返与事务开销。
- 分页与过滤：避免一次性加载大量数据。
- 缓存策略：对热点只读数据启用缓存（结合 CacheConfig）。
- 限流与退避：利用 RedisRateLimitPolicy 控制突发流量。
- 异步处理：对耗时导入任务采用异步化与重试机制。

## 故障排查指南
- 认证失败
  - 检查 API Key 是否有效、是否过期、是否被禁用
  - 确认请求头是否正确传递
- 权限不足
  - 确认当前用户/Key 具备管理员权限
- 校验失败
  - 检查必填字段、唯一性约束、枚举值范围
- 冲突错误
  - 检查名称或关联资源是否存在冲突
- 资源不存在
  - 检查 ID 是否正确、是否已被删除
- 速率限制
  - 降低请求频率或申请更高配额
- 统一错误响应
  - 查看 GlobalExceptionHandler 输出的标准错误结构

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 结论
管理 REST API 以清晰的层次与统一的异常处理为基础，配合安全策略与限流机制，提供了稳定、可扩展的管理能力。建议在生产环境开启限流、审计日志与监控告警，并定期审查策略与权限配置。

## 附录

### 认证与授权
- 认证方式：API Key（请求头携带）
- 授权模型：基于角色的访问控制（RBAC），管理端点需管理员角色
- 会话与 CSRF：控制台页面使用 CSRF 保护

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CsrfTokenModelAdvice.java](file://src/main/java/com/mcpgateway/management/controller/CsrfTokenModelAdvice.java)

### 数据模型概览
- ApiKeyCreateRequestDto：创建 API Key 的请求结构
- ApiKeyDto：API Key 的响应结构
- CollectionCreateRequestDto：创建集合的请求结构
- CollectionDto：集合的响应结构
- PolicyCreateRequestDto：创建策略的请求结构
- PolicyDto：策略的响应结构
- ToolCreateRequestDto：创建工具的请求结构
- ToolDto：工具的响应结构
- OpenApiImportRequestDto：导入 OpenAPI 的请求结构

章节来源
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [OpenApiImportRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/OpenApiImportRequestDto.java)

### 错误码速查表
- 400：请求参数校验失败
- 401：未认证或 API Key 无效
- 403：无权限访问
- 404：资源不存在
- 409：资源冲突
- 429：速率限制触发
- 500：服务器内部错误

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

### Swagger/OpenAPI 集成与交互测试
- 集成方式：在项目中引入 SpringDoc/Swagger 依赖并在 SecurityConfig 中放行文档路径
- 文档地址：/swagger-ui.html 或 /v3/api-docs（具体路径取决于配置）
- 交互测试：打开 Swagger UI，选择对应端点，填写请求体与头部参数后直接发送测试请求
- 注意事项：确保已配置正确的 API Key 与权限，以便在 UI 中完成鉴权

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
