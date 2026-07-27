# 集合管理API

<cite>
**本文引用的文件**   
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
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
10. [附录：API定义与示例](#附录api定义与示例)

## 简介
本文件为“集合管理API”的权威文档，覆盖工具集合的创建、管理、工具分配与客户端授权等能力。文档重点说明：
- 集合的组织结构与层次关系（含继承机制）
- 批量工具分配与权限控制
- 版本管理与一致性保证
- 完整的请求/响应格式与业务规则
- 集合、工具、客户端之间的关联关系

## 项目结构
集合管理相关代码位于 management 层，包含控制器、服务、DTO、实体与仓储；数据库迁移脚本定义了集合与工具、客户端的持久化模型。

```mermaid
graph TB
subgraph "管理层"
CC["CollectionController<br/>REST API"]
CCC["ConsoleCollectionController<br/>控制台API"]
CMS["CollectionManagementService<br/>集合业务逻辑"]
TMS["ToolManagementService<br/>工具业务逻辑"]
AS["AuthorizationService<br/>授权与策略"]
end
subgraph "数据层"
TCR["ToolCollectionRepository"]
TTR["ToolRepository"]
CTCR["ClientToolCollectionRepository"]
end
subgraph "实体与DTO"
TC["ToolCollection"]
CTC["ClientToolCollection"]
CReq["CollectionCreateRequestDto"]
CDto["CollectionDto"]
end
CC --> CMS
CCC --> CMS
CMS --> TCR
CMS --> TTR
CMS --> CTCR
CMS --> TMS
CMS --> AS
TMS --> TTR
AS --> CTCR
CReq --> TC
CDto --> TC
```

图表来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)

## 核心组件
- 控制器层
  - CollectionController：对外提供集合管理的REST接口（创建、更新、删除、查询、工具分配、客户端授权等）。
  - ConsoleCollectionController：面向控制台的管理接口，通常用于后台运维或批量操作。
- 服务层
  - CollectionManagementService：集合生命周期与工具分配、继承解析、版本管理等核心业务。
  - ToolManagementService：工具元数据与版本管理、变更传播等。
  - AuthorizationService：客户端授权策略评估与执行（如IP白名单、时间窗口、速率限制等）。
- 数据访问层
  - ToolCollectionRepository：集合实体的持久化访问。
  - ClientToolCollectionRepository：客户端-集合绑定关系的持久化访问。
  - ToolRepository：工具实体的持久化访问。
- 实体与DTO
  - ToolCollection：集合实体，支持层级与版本字段。
  - ClientToolCollection：客户端与集合的授权关系实体。
  - CollectionCreateRequestDto / CollectionDto：集合创建与返回的数据传输对象。

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)

## 架构总览
集合管理API采用分层架构：控制器接收HTTP请求，委托服务层执行业务逻辑，服务层通过仓储访问数据库实体，必要时调用工具与授权服务完成跨域操作。

```mermaid
sequenceDiagram
participant C as "客户端"
participant CC as "CollectionController"
participant CMS as "CollectionManagementService"
participant TMS as "ToolManagementService"
participant AS as "AuthorizationService"
participant R1 as "ToolCollectionRepository"
participant R2 as "ClientToolCollectionRepository"
participant R3 as "ToolRepository"
C->>CC : "POST /collections"
CC->>CMS : "createCollection(request)"
CMS->>R1 : "保存集合实体(含父集合/版本)"
CMS->>TMS : "校验工具存在性/版本兼容性"
TMS-->>CMS : "工具信息"
CMS-->>CC : "返回集合DTO"
CC-->>C : "201 Created + 集合信息"
```

图表来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)

## 详细组件分析

### 集合实体与层次关系
集合实体支持父子层级与版本字段，便于实现继承与多版本并存。

```mermaid
classDiagram
class ToolCollection {
+id
+name
+description
+parent_id
+version
+created_at
+updated_at
}
class ClientToolCollection {
+client_id
+collection_id
+policy_ref
+granted_at
}
class ToolRepository
class ToolCollectionRepository
class ClientToolCollectionRepository
ToolCollection <.. ToolCollection : "parent_id 自引用"
ClientToolCollection --> ToolCollection : "授权到集合"
ToolCollectionRepository --> ToolCollection : "持久化"
ClientToolCollectionRepository --> ClientToolCollection : "持久化"
ToolRepository --> ToolCollection : "工具归属/版本校验"
```

图表来源
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)

章节来源
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)

### 集合创建与更新流程
- 输入：集合名称、描述、可选父集合ID、初始版本、初始工具列表等。
- 处理：
  - 校验集合命名唯一性与层级合法性（避免循环引用）。
  - 校验工具存在性与版本兼容。
  - 写入集合实体并记录审计信息。
- 输出：集合DTO（含id、版本、父集合、工具清单等）。

```mermaid
flowchart TD
Start(["开始"]) --> Validate["校验请求参数<br/>名称/父集合/版本/工具列表"]
Validate --> Valid{"校验通过?"}
Valid -- "否" --> Err["返回错误码与消息"]
Valid -- "是" --> Persist["持久化集合实体"]
Persist --> Propagate["传播工具可见性/缓存刷新"]
Propagate --> Return["返回集合DTO"]
Err --> End(["结束"])
Return --> End
```

图表来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

### 工具分配与批量分配
- 单工具分配：将指定工具加入集合，支持版本选择。
- 批量分配：一次提交多个工具ID与版本，内部进行事务性处理，确保全部成功或全部回滚。
- 冲突处理：重复添加、版本不兼容、工具不存在等情况需返回明确错误码。

```mermaid
sequenceDiagram
participant C as "客户端"
participant CC as "CollectionController"
participant CMS as "CollectionManagementService"
participant TMS as "ToolManagementService"
participant R as "ToolCollectionRepository"
C->>CC : "PATCH /collections/{id}/tools (批量)"
CC->>CMS : "batchAssignTools(id, items)"
loop 遍历工具项
CMS->>TMS : "校验工具存在/版本"
TMS-->>CMS : "OK"
CMS->>R : "插入集合-工具关系"
end
CMS-->>CC : "返回分配结果统计"
CC-->>C : "200 OK + 结果摘要"
```

图表来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

### 客户端授权与权限控制
- 授权方式：将客户端与集合建立绑定关系，并可附加策略引用（如IP白名单、时间窗口、速率限制等）。
- 策略评估：在工具调用时由授权服务结合上下文进行动态评估。
- 撤销授权：解除客户端与集合的绑定，立即生效。

```mermaid
sequenceDiagram
participant Admin as "管理员"
participant CCC as "ConsoleCollectionController"
participant CMS as "CollectionManagementService"
participant AS as "AuthorizationService"
participant R as "ClientToolCollectionRepository"
Admin->>CCC : "POST /console/collections/{id}/clients"
CCC->>CMS : "authorizeClient(collectionId, clientId, policyRef)"
CMS->>AS : "评估策略有效性"
AS-->>CMS : "策略有效"
CMS->>R : "写入授权关系"
CMS-->>CCC : "返回授权结果"
CCC-->>Admin : "201 Created"
```

图表来源
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)

章节来源
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)

### 继承机制与版本管理
- 继承机制：集合可通过 parent_id 指向父集合，子集合默认继承父集合的工具集；可在子集合中覆盖或剔除特定工具。
- 版本管理：集合具备 version 字段，支持多版本并存；工具分配时可指定目标版本，确保向后兼容。
- 一致性保证：
  - 写路径使用事务，确保集合与工具关系的一致性。
  - 读路径可结合缓存加速，但需在写成功后失效或更新缓存。

```mermaid
flowchart TD
A["读取集合工具清单"] --> B["加载当前版本集合"]
B --> C{"是否存在父集合?"}
C -- "否" --> D["直接返回当前集合工具"]
C -- "是" --> E["递归加载父集合工具(按版本链)"]
E --> F["合并并去重(子覆盖父)"]
F --> G["返回最终工具清单"]
```

图表来源
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)

章节来源
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)

## 依赖关系分析
- 控制器依赖服务：CollectionController/ConsoleCollectionController 均依赖 CollectionManagementService。
- 服务间协作：CollectionManagementService 依赖 ToolManagementService（工具校验/版本）、AuthorizationService（策略评估）。
- 数据访问：各仓储分别对应实体，形成清晰的读写边界。
- 外部依赖：数据库迁移脚本定义集合、客户端-集合关系等表结构。

```mermaid
graph LR
CC["CollectionController"] --> CMS["CollectionManagementService"]
CCC["ConsoleCollectionController"] --> CMS
CMS --> TMS["ToolManagementService"]
CMS --> AS["AuthorizationService"]
CMS --> TCR["ToolCollectionRepository"]
CMS --> CTCR["ClientToolCollectionRepository"]
CMS --> TTR["ToolRepository"]
```

图表来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)
- [ToolRepository.java](file://src/main/java/com/mcpgateway/repository/ToolRepository.java)

## 性能考虑
- 批量操作：建议对批量工具分配与授权采用事务批处理，减少往返次数。
- 缓存策略：对只读的集合-工具映射进行缓存，并在写操作后失效。
- 索引优化：对集合ID、父集合ID、客户端ID、工具ID等常用查询字段建立索引。
- 分页与限流：对列表查询接口实施分页与限流，避免大结果集拖垮系统。

[本节为通用指导，无需源码引用]

## 故障排查指南
- 常见错误
  - 资源不存在：集合/工具/客户端ID无效。
  - 冲突：集合名重复、循环引用父集合、重复授权。
  - 策略违规：IP不在白名单、超出时间窗口或速率限制。
- 定位步骤
  - 检查控制器日志与异常堆栈。
  - 核对数据库约束与索引是否命中。
  - 验证策略配置与上下文参数是否正确。
- 恢复建议
  - 重试幂等操作（如查询、幂等的分配）。
  - 修正请求参数后重试。
  - 清理过期缓存或重建索引。

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)

## 结论
集合管理API围绕“集合-工具-客户端”的核心关系展开，通过分层架构与清晰的服务边界，实现了灵活的层次组织、版本管理与细粒度授权。建议在上线前完善监控告警、审计日志与压测报告，确保在高并发场景下的稳定性与一致性。

[本节为总结，无需源码引用]

## 附录：API定义与示例

### 集合管理接口
- 创建集合
  - 方法：POST
  - 路径：/collections
  - 请求体：集合名称、描述、父集合ID（可选）、初始版本（可选）、初始工具列表（可选）
  - 响应：集合DTO（含id、版本、父集合、工具清单等）
  - 状态码：201 Created
- 更新集合
  - 方法：PUT/PATCH
  - 路径：/collections/{id}
  - 请求体：可更新的字段（名称、描述、版本等）
  - 响应：集合DTO
  - 状态码：200 OK
- 删除集合
  - 方法：DELETE
  - 路径：/collections/{id}
  - 响应：空体或确认信息
  - 状态码：204 No Content
- 查询集合详情
  - 方法：GET
  - 路径：/collections/{id}
  - 响应：集合DTO
  - 状态码：200 OK
- 列出集合（分页）
  - 方法：GET
  - 路径：/collections?page=&size=&sort=
  - 响应：集合列表与分页信息
  - 状态码：200 OK

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionCreateRequestDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionCreateRequestDto.java)
- [CollectionDto.java](file://src/main/java/com/mcpgateway/management/dto/CollectionDto.java)

### 工具分配接口
- 单工具分配
  - 方法：POST
  - 路径：/collections/{id}/tools
  - 请求体：工具ID、版本（可选）
  - 响应：分配结果
  - 状态码：201 Created
- 批量工具分配
  - 方法：PATCH
  - 路径：/collections/{id}/tools/batch
  - 请求体：工具项数组（每项含工具ID、版本）
  - 响应：成功/失败计数与明细
  - 状态码：200 OK
- 移除工具
  - 方法：DELETE
  - 路径：/collections/{id}/tools/{toolId}
  - 响应：空体或确认信息
  - 状态码：204 No Content

章节来源
- [CollectionController.java](file://src/main/java/com/mcpgateway/management/controller/CollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [ToolManagementService.java](file://src/main/java/com/mcpgateway/management/service/ToolManagementService.java)
- [ToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ToolCollectionRepository.java)

### 客户端授权接口
- 授权客户端
  - 方法：POST
  - 路径：/collections/{id}/clients
  - 请求体：客户端ID、策略引用（可选）
  - 响应：授权结果
  - 状态码：201 Created
- 撤销授权
  - 方法：DELETE
  - 路径：/collections/{id}/clients/{clientId}
  - 响应：空体或确认信息
  - 状态码：204 No Content
- 查询已授权客户端
  - 方法：GET
  - 路径：/collections/{id}/clients
  - 响应：客户端列表（含策略引用）
  - 状态码：200 OK

章节来源
- [ConsoleCollectionController.java](file://src/main/java/com/mcpgateway/management/controller/ConsoleCollectionController.java)
- [CollectionManagementService.java](file://src/main/java/com/mcpgateway/management/service/CollectionManagementService.java)
- [AuthorizationService.java](file://src/main/java/com/mcpgateway/management/service/AuthorizationService.java)
- [ClientToolCollectionRepository.java](file://src/main/java/com/mcpgateway/repository/ClientToolCollectionRepository.java)

### 数据模型与一致性
- 集合实体
  - 关键字段：id、name、description、parent_id、version、created_at、updated_at
- 客户端-集合授权实体
  - 关键字段：client_id、collection_id、policy_ref、granted_at
- 一致性保证
  - 写路径事务：集合与工具/授权关系在同一事务内提交。
  - 读路径缓存：集合-工具映射可缓存，写后失效。
  - 约束与索引：唯一性约束与常用查询字段索引保障数据一致与性能。

章节来源
- [ToolCollection.java](file://src/main/java/com/mcpgateway/entity/ToolCollection.java)
- [ClientToolCollection.java](file://src/main/java/com/mcpgateway/entity/ClientToolCollection.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
