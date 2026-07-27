# 策略管理API

<cite>
**本文引用的文件**   
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [PolicyViolationException.java](file://src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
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
本文件为安全策略管理API的权威文档，覆盖以下能力：
- 策略类型：IP白名单、速率限制、时间窗口
- 生命周期：创建、查询、更新、删除、启用/禁用、批量操作（如适用）
- 评估与执行：策略优先级、冲突处理、生效机制与实时调整
- API规范：请求/响应格式、错误码说明、示例路径
- 性能优化建议与常见问题排查

## 项目结构
与安全策略相关的代码主要分布在以下包：
- management/controller：REST控制器，暴露策略管理接口
- management/service：策略管理服务，编排业务逻辑
- repository：持久化访问层
- entity：策略实体模型
- dto：请求/响应数据传输对象
- security/policy：策略定义、评估器与上下文

```mermaid
graph TB
subgraph "管理端"
PC["PolicyController<br/>公开API"]
CPC["ConsolePolicyController<br/>控制台API"]
end
subgraph "服务层"
PMS["PolicyManagementService<br/>策略管理服务"]
end
subgraph "数据层"
SPR["SecurityPolicyRepository<br/>策略仓储"]
SPE["SecurityPolicyEntity<br/>策略实体"]
end
subgraph "策略引擎"
RPE["ReactiveSecurityPolicyEvaluator<br/>策略评估器"]
IWP["IpWhitelistPolicy<br/>IP白名单策略"]
RRLP["RedisRateLimitPolicy<br/>速率限制策略"]
TWP["TimeWindowPolicy<br/>时间窗口策略"]
PEC["PolicyEvaluationContext<br/>评估上下文"]
PR["PolicyResult<br/>评估结果"]
end
PC --> PMS
CPC --> PMS
PMS --> SPR
SPR --> SPE
RPE --> IWP
RPE --> RRLP
RPE --> TWP
RPE --> PEC
RPE --> PR
```

图表来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 核心组件
- 策略控制器
  - PolicyController：对外提供策略管理的REST接口
  - ConsolePolicyController：面向控制台的管理接口（鉴权与权限控制可能不同）
- 策略管理服务
  - PolicyManagementService：封装策略CRUD、校验、冲突检测、排序与缓存刷新等
- 策略仓储与实体
  - SecurityPolicyRepository：策略数据的持久化访问
  - SecurityPolicyEntity：策略在数据库中的映射模型
- 策略DTO
  - PolicyCreateRequestDto：创建策略的请求体
  - PolicyDto：策略返回体
- 策略评估器与实现
  - ReactiveSecurityPolicyEvaluator：统一评估入口，按优先级顺序执行策略
  - IpWhitelistPolicy：IP白名单策略
  - RedisRateLimitPolicy：基于Redis的速率限制策略
  - TimeWindowPolicy：时间窗口策略
  - PolicyEvaluationContext：评估上下文（包含请求、客户端、工具等信息）
  - PolicyResult：评估结果（允许/拒绝、原因、元数据）

章节来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 架构总览
策略管理API采用分层架构：控制器接收HTTP请求，调用服务层进行业务编排，服务层通过仓储访问数据库，并在需要时触发策略评估。策略评估器根据配置的策略集合，按优先级依次执行，最终输出是否允许执行的决策。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Controller as "策略控制器"
participant Service as "策略管理服务"
participant Repo as "策略仓储"
participant DB as "数据库"
participant Evaluator as "策略评估器"
participant Impl as "具体策略实现"
Client->>Controller : "创建/更新/删除/查询策略"
Controller->>Service : "调用管理方法"
Service->>Repo : "持久化或读取策略"
Repo->>DB : "SQL操作"
DB-->>Repo : "返回结果"
Repo-->>Service : "策略实体"
Service-->>Controller : "DTO响应"
Controller-->>Client : "HTTP响应"
Note over Evaluator,Impl : "运行时评估流程"
Client->>Evaluator : "发起工具调用"
Evaluator->>Impl : "按优先级执行策略"
Impl-->>Evaluator : "允许/拒绝 + 原因"
Evaluator-->>Client : "放行或拦截"
```

图表来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)

## 详细组件分析

### REST API：策略管理
- 基础路径
  - 公开管理API：/api/v1/policies
  - 控制台管理API：/console/api/v1/policies
- 通用行为
  - 所有写操作需具备相应管理权限
  - 请求体遵循对应DTO字段约束
  - 响应体遵循PolicyDto结构
  - 错误统一由全局异常处理器转换为标准JSON错误响应

- 端点清单
  - 创建策略
    - 方法：POST
    - 路径：/api/v1/policies 或 /console/api/v1/policies
    - 请求体：PolicyCreateRequestDto
    - 响应：PolicyDto
    - 典型错误：
      - 参数校验失败：400
      - 策略冲突：409
      - 未授权/无权限：401/403
  - 查询策略列表
    - 方法：GET
    - 路径：/api/v1/policies 或 /console/api/v1/policies
    - 查询参数：type、enabled、priority、keyword等（如支持）
    - 响应：PolicyDto[]
  - 获取单个策略
    - 方法：GET
    - 路径：/api/v1/policies/{id} 或 /console/api/v1/policies/{id}
    - 响应：PolicyDto
    - 典型错误：404
  - 更新策略
    - 方法：PUT/PATCH
    - 路径：/api/v1/policies/{id} 或 /console/api/v1/policies/{id}
    - 请求体：PolicyCreateRequestDto（或部分字段）
    - 响应：PolicyDto
    - 典型错误：400、404、409
  - 删除策略
    - 方法：DELETE
    - 路径：/api/v1/policies/{id} 或 /console/api/v1/policies/{id}
    - 响应：空或确认信息
    - 典型错误：404
  - 启用/禁用策略
    - 方法：PATCH
    - 路径：/api/v1/policies/{id}/status 或 /console/api/v1/policies/{id}/status
    - 请求体：{ enabled: boolean }
    - 响应：PolicyDto
  - 批量操作（如支持）
    - 方法：POST
    - 路径：/api/v1/policies/batch 或 /console/api/v1/policies/batch
    - 请求体：[{ id, action }]
    - 响应：批量结果

- 请求/响应示例路径
  - 创建策略请求体参考：[PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
  - 策略返回体参考：[PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)

- 错误码说明
  - 400 参数校验失败：字段缺失、类型不合法、范围越界
  - 404 资源不存在：策略ID无效
  - 409 策略冲突：同类型策略在同一作用域存在互斥规则
  - 422 语义校验失败：策略配置自相矛盾
  - 500 内部错误：系统异常

章节来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)

### 策略类型与配置参数

#### IP白名单策略
- 作用域：客户端IP地址
- 关键配置项
  - type：固定值标识“ip_whitelist”
  - priority：数值越小优先级越高
  - enabled：是否启用
  - scope：作用域（全局/特定客户端/特定工具）
  - whitelist：允许的IP或CIDR列表
  - matchMode：匹配模式（精确/前缀/CIDR）
- 评估逻辑
  - 提取请求源IP
  - 若不在白名单中且matchMode命中拒绝条件，则拒绝
  - 否则放行
- 执行效果
  - 拒绝时返回403并附带拒绝原因
  - 放行继续后续策略评估

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

#### 速率限制策略
- 作用域：客户端、工具或全局维度
- 关键配置项
  - type：固定值标识“rate_limit”
  - priority：数值越小优先级越高
  - enabled：是否启用
  - scope：作用域
  - window：时间窗口（秒）
  - limit：窗口内最大请求数
  - keyBy：限流键维度（client_id、tool_id、global）
  - storage：存储后端（默认Redis）
- 评估逻辑
  - 计算限流键
  - 在指定窗口内计数
  - 超过limit则拒绝，否则放行并记录计数
- 执行效果
  - 拒绝时返回429并附带重试建议（如Retry-After）
  - 放行继续后续策略评估

章节来源
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

#### 时间窗口策略
- 作用域：时间段内的访问控制
- 关键配置项
  - type：固定值标识“time_window”
  - priority：数值越小优先级越高
  - enabled：是否启用
  - scope：作用域
  - windows：时间段列表（开始-结束，支持多段）
  - timezone：时区
  - allowOutside：是否在非窗口期允许
- 评估逻辑
  - 解析当前时间与时区
  - 判断是否落在任一窗口内
  - 根据allowOutside决定放行或拒绝
- 执行效果
  - 拒绝时返回403并附带原因
  - 放行继续后续策略评估

章节来源
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 策略评估与执行流程
- 评估入口
  - 统一由ReactiveSecurityPolicyEvaluator负责加载已启用的策略并按priority升序执行
- 评估上下文
  - PolicyEvaluationContext携带请求、客户端、工具、环境信息等
- 评估结果
  - PolicyResult表示允许/拒绝及原因、元数据
- 优先级与冲突
  - 优先级高的策略先执行；若早期策略拒绝，则短路后续评估
  - 冲突检测在服务层进行，避免互斥策略共存

```mermaid
flowchart TD
Start(["进入评估"]) --> Load["加载已启用策略<br/>按优先级排序"]
Load --> Loop{"遍历策略"}
Loop --> |下一个策略| Eval["执行策略评估"]
Eval --> Decision{"是否拒绝?"}
Decision --> |是| Reject["返回拒绝结果"]
Decision --> |否| Next["继续下一个策略"]
Next --> Loop
Loop --> |遍历完成| Allow["放行"]
Reject --> End(["结束"])
Allow --> End
```

图表来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 数据模型与关系
- 策略实体
  - 包含策略类型、优先级、作用域、配置JSON、状态、审计字段等
- DTO映射
  - PolicyCreateRequestDto用于创建/更新
  - PolicyDto用于返回展示

```mermaid
classDiagram
class SecurityPolicyEntity {
+id
+type
+priority
+enabled
+scope
+configJson
+createdAt
+updatedAt
}
class PolicyCreateRequestDto {
+type
+priority
+enabled
+scope
+config
}
class PolicyDto {
+id
+type
+priority
+enabled
+scope
+config
+createdAt
+updatedAt
}
class PolicyManagementService {
+create(request) PolicyDto
+update(id, request) PolicyDto
+delete(id) void
+list(filters) PolicyDto[]
+getById(id) PolicyDto
+toggleStatus(id, enabled) PolicyDto
}
class SecurityPolicyRepository {
+save(entity) SecurityPolicyEntity
+findById(id) Optional~SecurityPolicyEntity~
+findAll(filters) SecurityPolicyEntity[]
+deleteById(id) void
}
PolicyManagementService --> SecurityPolicyRepository : "使用"
PolicyManagementService --> SecurityPolicyEntity : "转换"
PolicyManagementService --> PolicyDto : "返回"
PolicyCreateRequestDto --> PolicyDto : "映射"
```

图表来源
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)

章节来源
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [PolicyCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyCreateRequestDto.java)
- [PolicyDto.java](file://src/main/java/com/mcpgateway/management/dto/PolicyDto.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)

## 依赖关系分析
- 控制器到服务：松耦合，职责清晰
- 服务到仓储：仅依赖接口，便于替换实现
- 评估器到策略实现：通过统一接口扩展新策略
- 异常处理：全局异常处理器统一收敛错误响应

```mermaid
graph LR
PC["PolicyController"] --> PMS["PolicyManagementService"]
CPC["ConsolePolicyController"] --> PMS
PMS --> SPR["SecurityPolicyRepository"]
SPR --> SPE["SecurityPolicyEntity"]
RPE["ReactiveSecurityPolicyEvaluator"] --> IWP["IpWhitelistPolicy"]
RPE --> RRLP["RedisRateLimitPolicy"]
RPE --> TWP["TimeWindowPolicy"]
```

图表来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)

章节来源
- [PolicyController.java](file://src/main/java/com/mcpgateway/management/controller/PolicyController.java)
- [ConsolePolicyController.java](file://src/main/java/com/mcpgateway/management/controller/ConsolePolicyController.java)
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [SecurityPolicyRepository.java](file://src/main/java/com/mcpgateway/repository/SecurityPolicyRepository.java)
- [SecurityPolicyEntity.java](file://src/main/java/com/mcpgateway/entity/SecurityPolicyEntity.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [TimeWindowPolicy.java](file://src/main/java/com/mcpgateway/security/policy/TimeWindowPolicy.java)

## 性能考虑
- 策略评估
  - 优先使用内存缓存热点策略，减少数据库访问
  - 对高并发场景，将限流计数下沉至Redis，保证分布式一致性
- 索引与查询
  - 对type、enabled、priority建立合适索引，提升列表与过滤效率
- 批处理
  - 批量更新策略后，异步刷新评估器缓存，避免阻塞请求
- 限流与时间窗口
  - 合理设置window与limit，避免过大计数导致内存压力
  - 时间窗口策略避免过多重叠区间，降低计算复杂度

## 故障排查指南
- 常见错误
  - 400 参数校验失败：检查请求体字段是否符合DTO约束
  - 404 资源不存在：确认策略ID有效
  - 409 策略冲突：检查同类型策略是否存在互斥配置
  - 422 语义校验失败：策略配置自相矛盾（如window为空）
  - 429 速率限制：降低请求频率或调整限流阈值
  - 403 被拒绝：检查IP白名单、时间窗口与优先级
- 定位步骤
  - 查看全局异常处理器的错误映射
  - 检查策略评估日志与PolicyResult的原因字段
  - 核对Redis连接与限流键是否正确生成
  - 验证策略优先级与作用域是否满足预期

章节来源
- [GlobalExceptionHandler.java](file://src/main/java/com/mcpgateway/common/exception/GlobalExceptionHandler.java)
- [PolicyViolationException.java](file://src/main/java/com/mcpgateway/common/exception/PolicyViolationException.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)
- [ValidationException.java](file://src/main/java/com/mcpgateway/common/exception/ValidationException.java)

## 结论
本API提供完善的安全策略管理能力，涵盖IP白名单、速率限制与时间窗口三类策略。通过统一的评估器与清晰的优先级机制，确保策略可组合、可扩展、可观测。建议在大规模部署中结合缓存与索引优化，并配合监控与告警保障稳定性。

## 附录

### 策略优先级与冲突处理
- 优先级
  - 数值越小优先级越高
  - 高优先级策略先执行，一旦拒绝即短路后续评估
- 冲突处理
  - 服务层在保存/更新时进行冲突检测，防止互斥策略共存
  - 冲突返回409，提示用户调整配置

章节来源
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ConflictException.java](file://src/main/java/com/mcpgateway/common/exception/ConflictException.java)

### 策略生效机制与实时调整
- 生效机制
  - 策略变更后，服务层刷新评估器缓存，新策略立即生效
- 实时调整
  - 支持动态启用/禁用策略，无需重启服务
  - 限流策略可通过Redis实时更新阈值

章节来源
- [PolicyManagementService.java](file://src/main/java/com/mcpgateway/management/service/PolicyManagementService.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
