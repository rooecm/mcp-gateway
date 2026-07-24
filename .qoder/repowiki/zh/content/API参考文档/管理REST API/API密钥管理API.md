# API密钥管理API

<cite>
**本文引用的文件**   
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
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
本文件为“API密钥管理API”的完整技术文档，覆盖API密钥的创建、查询、更新、删除与激活/停用等全生命周期操作。文档包含：
- 每个端点的HTTP方法、URL路径、请求参数与响应结构
- 密钥生成策略、有效期管理与权限绑定说明
- 完整的请求与响应示例（成功与失败场景）
- 安全注意事项、访问控制与最佳实践建议

## 项目结构
API密钥管理相关代码位于以下包中：
- 控制器层：对外暴露REST接口
- 服务层：业务逻辑编排
- 数据访问层：数据库读写
- 实体与DTO：领域模型与数据传输对象
- 安全过滤器与认证管理器：请求鉴权与策略评估
- 异常处理：统一错误响应

```mermaid
graph TB
subgraph "控制器层"
C1["ApiKeyController<br/>公开API"]
C2["ConsoleApiKeyController<br/>控制台API"]
end
subgraph "服务层"
S1["ApiKeyManagementService<br/>业务编排"]
end
subgraph "数据访问层"
R1["ApiKeyRepository<br/>JPA Repository"]
end
subgraph "实体与DTO"
E1["ApiKey<br/>实体"]
D1["ApiKeyDto<br/>响应DTO"]
D2["ApiKeyCreateRequestDto<br/>创建请求DTO"]
end
subgraph "安全"
F1["ApiKeyAuthWebFilter<br/>过滤鉴权"]
M1["ApiKeyReactiveAuthenticationManager<br/>认证管理器"]
end
subgraph "异常处理"
X1["GlobalExceptionHandler<br/>全局异常"]
X2["ApiKeyInvalidException<br/>无效密钥异常"]
X3["ResourceNotFoundException<br/>资源不存在异常"]
end
C1 --> S1
C2 --> S1
S1 --> R1
S1 --> E1
S1 --> D1
S1 --> D2
F1 --> M1
C1 -.-> F1
C2 -.-> F1
X1 --> C1
X1 --> C2
```

图表来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)

## 核心组件
- ApiKeyController：面向外部客户端的API密钥管理接口
- ConsoleApiKeyController：面向管理控制台的管理接口
- ApiKeyManagementService：封装密钥创建、查询、更新、删除、激活/停用的业务编排
- ApiKeyRepository：基于JPA的数据访问接口
- ApiKey实体与DTO：领域模型与传输对象
- ApiKeyAuthWebFilter与ApiKeyReactiveAuthenticationManager：请求级鉴权与认证流程
- GlobalExceptionHandler及专用异常：统一错误响应

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)

## 架构总览
API密钥管理采用分层架构：控制器接收HTTP请求，调用服务层进行业务编排，服务层通过仓库访问持久化存储；安全过滤器在请求进入控制器前完成鉴权与策略评估。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Manager as "ApiKeyReactiveAuthenticationManager"
participant Controller as "ApiKeyController"
participant Service as "ApiKeyManagementService"
participant Repo as "ApiKeyRepository"
Client->>Filter : "携带X-API-Key的请求"
Filter->>Manager : "提取并校验密钥"
Manager-->>Filter : "认证成功/失败"
alt 认证成功
Filter->>Controller : "放行到控制器"
Controller->>Service : "调用业务方法"
Service->>Repo : "读取/写入数据"
Repo-->>Service : "返回结果"
Service-->>Controller : "业务结果"
Controller-->>Client : "标准响应"
else 认证失败
Filter-->>Client : "401/403 错误"
end
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)

## 详细组件分析

### 实体与数据模型
- ApiKey实体：表示API密钥记录，包含标识、名称、状态、过期时间、权限集合等字段
- ApiKeyDto：对外响应的密钥信息（通常不包含敏感明文）
- ApiKeyCreateRequestDto：创建密钥时的入参（如名称、有效期、权限等）

```mermaid
classDiagram
class ApiKey {
+id
+name
+status
+expiresAt
+permissions
+createdAt
+updatedAt
}
class ApiKeyDto {
+id
+name
+status
+expiresAt
+permissions
}
class ApiKeyCreateRequestDto {
+name
+expiresAt
+permissions
}
ApiKey <.. ApiKeyDto : "映射"
ApiKeyCreateRequestDto --> ApiKey : "转换为实体"
```

图表来源
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)

章节来源
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)

### 控制器层API定义

#### 公开API（ApiKeyController）
- 创建API密钥
  - 方法：POST
  - 路径：/api/v1/apikeys
  - 请求体：ApiKeyCreateRequestDto（包含名称、有效期、权限等）
  - 响应：ApiKeyDto（包含新创建的密钥ID、名称、状态、过期时间、权限等）
  - 成功示例：
    - 请求：{"name":"my-key","expiresAt":"2025-12-31T23:59:59Z","permissions":["tools.read","tools.execute"]}
    - 响应：{"id":"k_abc123","name":"my-key","status":"ACTIVE","expiresAt":"2025-12-31T23:59:59Z","permissions":["tools.read","tools.execute"]}
  - 失败示例：
    - 400 参数校验失败：{"error":"VALIDATION_ERROR","message":"expiresAt格式不正确"}
    - 409 重复或冲突：{"error":"CONFLICT","message":"名称已存在"}
- 查询API密钥列表
  - 方法：GET
  - 路径：/api/v1/apikeys
  - 查询参数：page、size、keyword（可选）
  - 响应：分页列表（包含条目数组与分页元信息）
  - 成功示例：
    - 响应：{"items":[{"id":"k_abc123","name":"my-key","status":"ACTIVE","expiresAt":"2025-12-31T23:59:59Z","permissions":["tools.read","tools.execute"]}],"total":1,"page":1,"size":20}
- 查询单个API密钥详情
  - 方法：GET
  - 路径：/api/v1/apikeys/{id}
  - 路径参数：id（字符串）
  - 响应：ApiKeyDto
  - 失败示例：
    - 404 未找到：{"error":"NOT_FOUND","message":"密钥不存在"}
- 更新API密钥
  - 方法：PUT
  - 路径：/api/v1/apikeys/{id}
  - 请求体：可更新的字段（如名称、过期时间、权限）
  - 响应：更新后的ApiKeyDto
  - 失败示例：
    - 404 未找到：{"error":"NOT_FOUND","message":"密钥不存在"}
- 删除API密钥
  - 方法：DELETE
  - 路径：/api/v1/apikeys/{id}
  - 路径参数：id（字符串）
  - 响应：空体或确认消息
  - 失败示例：
    - 404 未找到：{"error":"NOT_FOUND","message":"密钥不存在"}
- 激活/停用API密钥
  - 方法：PATCH
  - 路径：/api/v1/apikeys/{id}/status
  - 请求体：{"status":"ACTIVE"|"INACTIVE"}
  - 响应：更新后的ApiKeyDto
  - 失败示例：
    - 400 非法状态值：{"error":"VALIDATION_ERROR","message":"status必须为ACTIVE或INACTIVE"}
    - 404 未找到：{"error":"NOT_FOUND","message":"密钥不存在"}

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyCreateRequestDto.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)

#### 控制台API（ConsoleApiKeyController）
- 提供与管理后台一致的API，用于控制台页面或内部工具调用
- 方法与路径与公开API类似，但受控制台访问控制保护
- 典型用途：管理员批量管理、审计导出、系统初始化等

章节来源
- [ConsoleApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleApiKeyController.java)

### 服务层业务编排（ApiKeyManagementService）
- 创建密钥
  - 输入：ApiKeyCreateRequestDto
  - 输出：ApiKeyDto
  - 行为：校验参数、生成唯一密钥标识、设置默认状态与过期时间、持久化、返回DTO
- 查询列表
  - 输入：分页与筛选条件
  - 输出：分页结果
  - 行为：构建查询、排序、分页
- 查询详情
  - 输入：id
  - 输出：ApiKeyDto
  - 行为：按id查找，不存在抛资源不存在异常
- 更新
  - 输入：id与更新字段
  - 输出：ApiKeyDto
  - 行为：加载实体、合并更新、校验约束、持久化
- 删除
  - 输入：id
  - 行为：加载实体、删除、记录日志（可选）
- 激活/停用
  - 输入：id与目标状态
  - 输出：ApiKeyDto
  - 行为：加载实体、更新状态、持久化

章节来源
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)

### 数据访问层（ApiKeyRepository）
- 基于JPA的Repository接口，提供按id查询、分页查询、保存、删除等方法
- 支持索引优化（如按名称、状态、过期时间）

章节来源
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)

### 安全与鉴权
- ApiKeyAuthWebFilter：从请求头提取X-API-Key，交由认证管理器验证
- ApiKeyReactiveAuthenticationManager：根据密钥查找记录、校验状态与有效期、评估安全策略
- 安全策略：结合SecurityPolicyEntity实现IP白名单、时间窗口、速率限制等

```mermaid
flowchart TD
Start(["请求进入"]) --> Extract["提取X-API-Key"]
Extract --> Lookup["查找密钥记录"]
Lookup --> Exists{"记录存在?"}
Exists -- "否" --> Deny["拒绝访问(401/403)"]
Exists -- "是" --> CheckStatus["检查状态(ACTIVE?)"]
CheckStatus -- "否" --> Deny
CheckStatus --> CheckExpiry["检查是否过期"]
CheckExpiry -- "已过期" --> Deny
CheckExpiry --> PolicyEval["执行安全策略评估"]
PolicyEval --> PolicyPass{"策略通过?"}
PolicyPass -- "否" --> Deny
PolicyPass --> Allow["放行至控制器"]
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)

### 异常与错误响应
- 全局异常处理器将业务异常转换为统一的JSON错误响应
- 常见异常：
  - ApiKeyInvalidException：密钥无效或认证失败
  - ResourceNotFoundException：资源不存在
  - 其他通用异常由全局处理器捕获

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Controller as "控制器"
participant Service as "服务层"
participant Handler as "GlobalExceptionHandler"
Client->>Controller : "请求"
Controller->>Service : "调用业务方法"
Service-->>Controller : "抛出异常"
Controller->>Handler : "触发全局异常处理"
Handler-->>Client : "统一错误响应{error,message}"
```

图表来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)

## 依赖分析
- 控制器依赖服务层，服务层依赖仓库与实体/DTO
- 安全过滤器与认证管理器在请求到达控制器之前执行
- 异常处理器集中处理各层抛出的异常

```mermaid
graph LR
A["ApiKeyController"] --> B["ApiKeyManagementService"]
B --> C["ApiKeyRepository"]
B --> D["ApiKey实体/DTO"]
E["ApiKeyAuthWebFilter"] --> F["ApiKeyReactiveAuthenticationManager"]
G["GlobalExceptionHandler"] --> A
```

图表来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

章节来源
- [ApiKeyController.java](file://src/main/java/com/mcpgateway/management/controller/ApiKeyController.java)
- [ApiKeyManagementService.java](file://src/main/java/com/mcpgateway/management/service/ApiKeyManagementService.java)
- [ApiKeyRepository.java](file://src/main/java/com/mcpgateway/repository/ApiKeyRepository.java)
- [ApiKey.java](file://src/main/java/com/mcpgateway/entity/ApiKey.java)
- [ApiKeyDto.java](file://src/main/java/com/mcpgateway/management/dto/ApiKeyDto.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 性能考虑
- 使用分页与关键词过滤减少大数据量查询开销
- 对常用查询字段建立索引（如名称、状态、过期时间）
- 缓存热点密钥信息（如认证阶段），降低数据库压力
- 合理设置过期时间与自动清理策略，避免历史数据膨胀

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 401/403 认证失败
  - 检查请求头是否包含正确的X-API-Key
  - 确认密钥状态为ACTIVE且未过期
  - 查看安全策略（IP白名单、时间窗口、速率限制）是否拦截
- 404 资源不存在
  - 确认id是否正确
  - 检查是否已被删除
- 400 参数校验失败
  - 检查请求体字段类型与格式（如日期时间）
  - 检查必填字段是否缺失
- 409 冲突
  - 检查名称是否重复或其他唯一约束

章节来源
- [ApiKeyInvalidException.java](file://src/main/java/com/mcpgateway/common/exception/ApiKeyInvalidException.java)
- [ResourceNotFoundException.java](file://src/main/java/com/mcpgateway/common/exception/ResourceNotFoundException.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)

## 结论
API密钥管理API提供了完整的密钥生命周期管理能力，并通过过滤器与认证管理器实现细粒度的访问控制与安全策略评估。遵循本文档的规范与最佳实践，可有效保障密钥的安全性与系统的稳定性。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 数据库模式参考
- 表结构与字段定义请参考迁移脚本

章节来源
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
