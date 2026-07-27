# 工具管理API

<cite>
**本文引用的文件**   
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [ParamMappingDto.java](file://src/main/java/com/mcpgateway/management/dto/ParamMappingDto.java)
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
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
本文件为“工具管理API”的权威文档，覆盖工具的创建、读取、更新、删除等REST端点，以及工具注册、配置管理与批量操作。文档包含HTTP方法、URL模式、请求参数与响应格式说明，数据验证规则、权限要求与业务约束，错误处理约定，OpenAPI规范集成信息与API测试指南。读者无需深入源码即可理解并正确使用该API。

## 项目结构
工具管理相关代码位于 management 层（控制器、服务、DTO）、entity 实体层、repository 数据访问层，以及 security 安全过滤与 config 配置。整体采用分层架构：
- 控制器层：暴露REST接口，负责参数校验与响应封装
- 服务层：实现业务逻辑，协调多个仓储进行CRUD与批量操作
- 仓储层：基于R2DBC对数据库进行异步读写
- 实体层：定义工具及其关联配置的数据模型
- 安全层：统一鉴权与异常处理

```mermaid
graph TB
subgraph "控制器层"
CT["ConsoleToolController"]
TC["ToolController"]
end
subgraph "服务层"
TMS["ToolManagementService"]
end
subgraph "仓储层"
TR["ToolRepository"]
THR["ToolHttpRepository"]
TMNR["ToolMcpNativeRepository"]
TPMR["ToolParamMappingRepository"]
TOMR["ToolOutputMappingRepository"]
end
subgraph "实体层"
ETool["Tool"]
EHttp["ToolHttp"]
EMcp["ToolMcpNative"]
EParam["ToolParamMapping"]
EOut["ToolOutputMapping"]
end
subgraph "安全与异常"
SAF["ApiKeyAuthWebFilter"]
SEC["SecurityConfig"]
GEX["GlobalExceptionHandler"]
end
CT --> TMS
TC --> TMS
TMS --> TR
TMS --> THR
TMS --> TMNR
TMS --> TPMR
TMS --> TOMR
TR --> ETool
THR --> EHttp
TMNR --> EMcp
TPMR --> EParam
TOMR --> EOut
SAF --> SEC
GEX --> SAF
```

图表来源
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

章节来源
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)

## 核心组件
- 控制器
  - ConsoleToolController：面向控制台的管理端点，提供工具全生命周期管理与批量操作
  - ToolController：面向外部或内部服务的轻量工具查询端点（如只读）
- 服务
  - ToolManagementService：封装工具CRUD、批量导入/导出、配置映射维护等核心业务
- DTO
  - ToolCreateRequestDto：创建工具时的入参结构
  - ToolDto：返回给调用方的工具信息结构
  - ParamMappingDto：参数映射配置项
- 实体
  - Tool：工具主记录
  - ToolHttp：HTTP类型工具的配置
  - ToolMcpNative：MCP原生工具的配置
  - ToolParamMapping：输入参数映射
  - ToolOutputMapping：输出结果映射
- 仓储
  - 对应各实体的Repository，提供异步持久化能力

章节来源
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [ParamMappingDto.java](file://src/main/java/com/mcpgateway/management/dto/ParamMappingDto.java)
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

## 架构总览
下图展示了从客户端到控制器的请求路径、鉴权流程、服务编排与数据持久化的整体交互。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Controller as "ConsoleToolController/ToolController"
participant Service as "ToolManagementService"
participant Repo as "各Repository"
participant DB as "数据库(R2DBC)"
Client->>Filter : "携带API Key的请求"
Filter->>Filter : "校验API Key与权限"
Filter-->>Client : "鉴权失败则返回401/403"
Filter->>Controller : "鉴权通过转发请求"
Controller->>Service : "调用业务方法(创建/读取/更新/删除/批量)"
Service->>Repo : "执行CRUD与批量操作"
Repo->>DB : "异步SQL执行"
DB-->>Repo : "返回结果"
Repo-->>Service : "聚合结果"
Service-->>Controller : "业务结果"
Controller-->>Client : "标准化JSON响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)

## 详细组件分析

### 工具管理端点（控制台）
- 基础路径
  - /api/tools
- 认证方式
  - 使用API Key作为认证凭据，由过滤器在请求进入控制器前完成校验
- 通用行为
  - 所有写操作需具备相应权限；未授权返回401/403
  - 请求体需满足DTO校验规则，否则返回422
  - 资源不存在时返回404
  - 冲突（如唯一键冲突）返回409
  - 全局异常处理器统一包装错误响应

#### 列表工具
- 方法：GET
- URL：/api/tools
- 查询参数
  - page：页码，默认1
  - size：每页大小，默认20
  - keyword：关键字搜索（名称/描述）
  - type：工具类型筛选（http/mcp_native）
- 成功响应
  - 状态码：200
  - 响应体：分页对象，包含工具列表与分页元信息
- 错误
  - 401/403：鉴权失败
  - 422：参数校验失败
  - 5xx：服务端异常

#### 获取单个工具
- 方法：GET
- URL：/api/tools/{id}
- 路径参数
  - id：工具ID
- 成功响应
  - 状态码：200
  - 响应体：工具详情（含HTTP/MCP原生配置与映射）
- 错误
  - 404：工具不存在
  - 401/403：鉴权失败

#### 创建工具
- 方法：POST
- URL：/api/tools
- 请求体
  - 使用 ToolCreateRequestDto，包含工具基本信息、类型、HTTP或MCP原生配置、参数映射与输出映射
- 成功响应
  - 状态码：201
  - 响应体：已创建的工具详情
- 错误
  - 409：工具标识冲突
  - 422：请求体验证失败
  - 401/403：鉴权失败

#### 更新工具
- 方法：PUT
- URL：/api/tools/{id}
- 路径参数
  - id：工具ID
- 请求体
  - 同创建，支持增量更新
- 成功响应
  - 状态码：200
  - 响应体：更新后的工具详情
- 错误
  - 404：工具不存在
  - 409：唯一性冲突
  - 422：请求体验证失败
  - 401/403：鉴权失败

#### 删除工具
- 方法：DELETE
- URL：/api/tools/{id}
- 路径参数
  - id：工具ID
- 成功响应
  - 状态码：204：无内容
- 错误
  - 404：工具不存在
  - 401/403：鉴权失败

#### 批量导入工具
- 方法：POST
- URL：/api/tools/batch/import
- 请求体
  - 数组形式的工具创建请求集合
- 成功响应
  - 状态码：200
  - 响应体：导入结果统计（成功数、失败数、错误明细）
- 错误
  - 422：批量请求体验证失败
  - 401/403：鉴权失败

#### 批量删除工具
- 方法：POST
- URL：/api/tools/batch/delete
- 请求体
  - 工具ID数组
- 成功响应
  - 状态码：200
  - 响应体：删除结果统计
- 错误
  - 401/403：鉴权失败

#### 批量启用/停用
- 方法：POST
- URL：/api/tools/batch/status
- 请求体
  - { ids: string[], enabled: boolean }
- 成功响应
  - 状态码：200
  - 响应体：状态变更结果统计
- 错误
  - 401/403：鉴权失败

章节来源
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [ParamMappingDto.java](file://src/main/java/com/mcpgateway/management/dto/ParamMappingDto.java)

### 工具查询端点（只读）
- 基础路径
  - /api/tools
- 认证方式
  - 可选：根据安全策略可允许匿名或需要API Key
- 典型端点
  - GET /api/tools/{id}：获取工具详情
  - GET /api/tools：列出工具（支持分页与筛选）
- 成功响应
  - 状态码：200
  - 响应体：工具详情或分页列表
- 错误
  - 404：工具不存在
  - 401/403：鉴权失败（若开启）

章节来源
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)

### 数据模型与关系
```mermaid
erDiagram
TOOL {
uuid id PK
string name
string description
enum type
boolean enabled
timestamp created_at
timestamp updated_at
}
TOOL_HTTP {
uuid id PK
uuid tool_id FK
string url
string method
map headers
text body_template
}
TOOL_MCP_NATIVE {
uuid id PK
uuid tool_id FK
string handler_class
map native_config
}
TOOL_PARAM_MAPPING {
uuid id PK
uuid tool_id FK
string source_key
string target_key
string transform
}
TOOL_OUTPUT_MAPPING {
uuid id PK
uuid tool_id FK
string source_field
string target_field
string transform
}
TOOL ||--o{ TOOL_HTTP : "has one"
TOOL ||--o{ TOOL_MCP_NATIVE : "has one"
TOOL ||--o{ TOOL_PARAM_MAPPING : "has many"
TOOL ||--o{ TOOL_OUTPUT_MAPPING : "has many"
```

图表来源
- [Tool.java](file://src/main/java/com/mcpgateway/entity/Tool.java)
- [ToolHttp.java](file://src/main/java/com/mcpgateway/entity/ToolHttp.java)
- [ToolMcpNative.java](file://src/main/java/com/mcpgateway/entity/ToolMcpNative.java)
- [ToolParamMapping.java](file://src/main/java/com/mcpgateway/entity/ToolParamMapping.java)
- [ToolOutputMapping.java](file://src/main/java/com/mcpgateway/entity/ToolOutputMapping.java)

### 关键业务流程时序

#### 创建工具（含配置与映射）
```mermaid
sequenceDiagram
participant C as "客户端"
participant Ctrl as "ConsoleToolController"
participant Svc as "ToolManagementService"
participant R1 as "ToolRepository"
participant R2 as "ToolHttpRepository"
participant R3 as "ToolMcpNativeRepository"
participant R4 as "ToolParamMappingRepository"
participant R5 as "ToolOutputMappingRepository"
C->>Ctrl : "POST /api/tools"
Ctrl->>Svc : "createTool(dto)"
Svc->>R1 : "保存工具主记录"
alt "类型为HTTP"
Svc->>R2 : "保存HTTP配置"
else "类型为MCP原生"
Svc->>R3 : "保存MCP原生配置"
end
Svc->>R4 : "批量保存参数映射"
Svc->>R5 : "批量保存输出映射"
Svc-->>Ctrl : "返回工具详情"
Ctrl-->>C : "201 Created"
```

图表来源
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)

#### 批量导入工具
```mermaid
flowchart TD
Start(["开始"]) --> Validate["校验批量请求体"]
Validate --> Valid{"校验通过?"}
Valid -- "否" --> Err422["返回422 校验错误"]
Valid -- "是" --> Iterate["遍历工具条目"]
Iterate --> Create["逐项创建工具(含配置与映射)"]
Create --> Collect["收集成功/失败统计"]
Collect --> Return["返回200 导入结果"]
Err422 --> End(["结束"])
Return --> End
```

图表来源
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)

### 数据验证规则
- 必填字段
  - 工具名称、类型、标识符等基础字段
- 唯一性约束
  - 工具标识符全局唯一，重复将触发409冲突
- 类型约束
  - HTTP工具需提供URL与方法；MCP原生工具需提供处理器类名
- 映射约束
  - 参数映射与输出映射的键名需符合命名规范，转换表达式需合法
- 分页与筛选
  - page与size需在合理范围，keyword长度限制，type仅允许枚举值

章节来源
- [ToolCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolCreateRequestDto.java)
- [ToolDto.java](file://src/main/java/com/mcpgateway/management/dto/ToolDto.java)
- [ParamMappingDto.java](file://src/main/java/com/mcpgateway/management/dto/ParamMappingDto.java)

### 权限与安全
- API Key鉴权
  - 所有管理端点默认需要API Key；过滤器在请求进入控制器前完成校验
- 安全配置
  - 可通过安全配置调整放行路径与鉴权策略
- 错误响应
  - 鉴权失败返回401/403；其他异常由全局异常处理器统一封装

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 依赖关系分析
- 控制器依赖服务，服务组合多个仓储完成事务性操作
- 仓储与实体一一对应，遵循单一职责
- 安全过滤器前置拦截，保障接口安全
- 全局异常处理器集中处理各类异常，保证响应一致性

```mermaid
classDiagram
class ConsoleToolController
class ToolController
class ToolManagementService
class ToolRepository
class ToolHttpRepository
class ToolMcpNativeRepository
class ToolParamMappingRepository
class ToolOutputMappingRepository
class ApiKeyAuthWebFilter
class SecurityConfig
class GlobalExceptionHandler
ConsoleToolController --> ToolManagementService : "调用"
ToolController --> ToolManagementService : "调用"
ToolManagementService --> ToolRepository : "使用"
ToolManagementService --> ToolHttpRepository : "使用"
ToolManagementService --> ToolMcpNativeRepository : "使用"
ToolManagementService --> ToolParamMappingRepository : "使用"
ToolManagementService --> ToolOutputMappingRepository : "使用"
ApiKeyAuthWebFilter --> SecurityConfig : "配置"
GlobalExceptionHandler --> ApiKeyAuthWebFilter : "捕获异常"
```

图表来源
- [ConsoleToolController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleToolController.java)
- [ToolController.java](file://src/main/java/com/mcpgateway/management/controller/ToolController.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolHttpRepository.java](file://src/main/java/com/mcpgateway/repository/ToolHttpRepository.java)
- [ToolMcpNativeRepository.java](file://src/main/java/com/mcpgateway/repository/ToolMcpNativeRepository.java)
- [ToolParamMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolParamMappingRepository.java)
- [ToolOutputMappingRepository.java](file://src/main/java/com/mcpgateway/repository/ToolOutputMappingRepository.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 性能考虑
- 异步I/O：仓储层基于R2DBC，避免阻塞线程，提升吞吐
- 批量操作：批量导入/删除减少往返次数，降低网络开销
- 分页与筛选：列表接口默认分页，避免一次性加载大量数据
- 缓存建议：热点工具详情可按需引入缓存层（例如Redis），注意失效策略
- 连接池：合理配置数据库连接池与超时，避免资源耗尽

## 故障排查指南
- 常见错误码
  - 401/403：API Key缺失或无效、权限不足
  - 404：工具不存在
  - 409：唯一性冲突（如工具标识重复）
  - 422：请求体验证失败（字段缺失、格式错误）
  - 5xx：服务端异常（数据库不可用、上游服务超时等）
- 定位步骤
  - 检查API Key是否正确传递且具备所需权限
  - 核对请求体是否符合DTO校验规则
  - 查看全局异常处理器输出的错误消息与堆栈
  - 确认数据库连接与迁移脚本是否就绪
- 日志与监控
  - 结合Actuator与健康检查观察系统状态
  - 关注慢查询与连接池指标，必要时优化索引与查询

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)

## 结论
工具管理API以清晰的分层架构与统一的异常处理为基础，提供了完整的工具CRUD与批量管理能力。通过API Key鉴权与严格的数据校验，确保接口安全与数据一致性。建议在高频场景下引入缓存与索引优化，进一步提升性能与稳定性。

## 附录

### OpenAPI规范集成信息
- 生成方式
  - 可在项目中集成SpringDoc/OpenAPI注解，自动生成工具管理API的OpenAPI文档
  - 建议为控制器与服务方法添加注解，描述端点、参数、响应与错误
- 访问地址
  - 通常可通过 /v3/api-docs 或 /swagger-ui.html 访问生成的文档页面
- 版本管理
  - 建议按模块划分分组，保持工具管理API独立成组，便于检索与维护

[本节为概念性说明，不直接分析具体文件]

### API测试指南
- 环境准备
  - 启动应用并确保数据库可用
  - 准备有效的API Key
- 基本用例
  - 创建工具：POST /api/tools，提交完整请求体
  - 查询工具：GET /api/tools/{id}
  - 更新工具：PUT /api/tools/{id}
  - 删除工具：DELETE /api/tools/{id}
  - 批量导入：POST /api/tools/batch/import
  - 批量删除：POST /api/tools/batch/delete
  - 批量状态变更：POST /api/tools/batch/status
- 断言要点
  - 状态码符合预期
  - 响应体结构与字段完整
  - 错误消息明确且可定位问题
- 自动化建议
  - 使用Postman/Newman或JUnit+RestAssured编写端到端用例
  - 针对边界条件与异常路径补充用例（空体、非法类型、重复标识等）

[本节为概念性说明，不直接分析具体文件]
