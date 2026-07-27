# MCP SDK解耦实施计划

<cite>
**本文档引用的文件**   
- [pom.xml](file://pom.xml)
- [mcp-adapter/pom.xml](file://mcp-adapter/pom.xml)
- [mcp-admin/pom.xml](file://mcp-admin/pom.xml)
- [mcp-common/pom.xml](file://mcp-common/pom.xml)
- [mcp-gateway-app/pom.xml](file://mcp-gateway-app/pom.xml)
- [mcp-registry/pom.xml](file://mcp-registry/pom.xml)
- [mcp-runtime/pom.xml](file://mcp-runtime/pom.xml)
- [mcp-security/pom.xml](file://mcp-security/pom.xml)
- [mcp-storage/pom.xml](file://mcp-storage/pom.xml)
- [docker-compose.yml](file://docker-compose.yml)
- [docs/MCP_SDK_解耦实施计划.md](file://docs/MCP_SDK_解耦实施计划.md)
- [docs/MCP_Gateway_系统实现方案.md](file://docs/MCP_Gateway_系统实现方案.md)
</cite>

## 目录
1. [引言](#引言)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖分析](#依赖分析)
7. [性能考虑](#性能考虑)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 引言
本文件面向MCP Gateway项目的SDK解耦实施，目标是将MCP SDK与网关运行时、存储、安全、注册中心、适配器及控制台等模块进行清晰解耦，形成可独立演进、可替换的SDK层。通过分层与接口抽象，使SDK仅关注协议与工具调用契约，其他能力（如传输、会话、安全策略、持久化）以插件或端口方式接入，从而提升可测试性、可扩展性与部署灵活性。

## 项目结构
本项目采用多模块Maven工程，按职责划分：
- mcp-common：通用异常、工具类、WebClient配置、Actuator配置与安全上下文
- mcp-security：API Key认证、策略评估、限流与时窗控制
- mcp-storage：R2DBC实体、Repository与数据库迁移脚本
- mcp-registry：工具注册、集群同步与执行处理器
- mcp-runtime：SSE传输、会话管理（Redis）、请求处理控制器
- mcp-adapter：HTTP/原生工具适配客户端与处理器
- mcp-admin：管理控制台（Controller/Service/DTO/模板与静态资源）
- mcp-gateway-app：应用启动入口与配置文件
- docker-compose.yml：容器编排
- docs：设计文档与解耦计划

```mermaid
graph TB
subgraph "应用"
APP["mcp-gateway-app"]
end
subgraph "核心能力"
COMMON["mcp-common"]
SECURITY["mcp-security"]
STORAGE["mcp-storage"]
REGISTRY["mcp-registry"]
RUNTIME["mcp-runtime"]
ADAPTER["mcp-adapter"]
ADMIN["mcp-admin"]
end
DB["数据库(R2DBC)"]
REDIS["Redis(会话/缓存/集群同步)"]
APP --> RUNTIME
APP --> SECURITY
APP --> REGISTRY
APP --> ADAPTER
APP --> ADMIN
RUNTIME --> COMMON
RUNTIME --> SECURITY
RUNTIME --> REGISTRY
RUNTIME --> STORAGE
REGISTRY --> STORAGE
REGISTRY --> REDIS
SECURITY --> COMMON
SECURITY --> REDIS
ADAPTER --> COMMON
ADMIN --> STORAGE
ADMIN --> SECURITY
ADMIN --> REGISTRY
STORAGE --> DB
```

图表来源
- [pom.xml](file://pom.xml)
- [mcp-gateway-app/pom.xml](file://mcp-gateway-app/pom.xml)
- [mcp-runtime/pom.xml](file://mcp-runtime/pom.xml)
- [mcp-security/pom.xml](file://mcp-security/pom.xml)
- [mcp-registry/pom.xml](file://mcp-registry/pom.xml)
- [mcp-adapter/pom.xml](file://mcp-adapter/pom.xml)
- [mcp-admin/pom.xml](file://mcp-admin/pom.xml)
- [mcp-storage/pom.xml](file://mcp-storage/pom.xml)
- [mcp-common/pom.xml](file://mcp-common/pom.xml)

章节来源
- [pom.xml](file://pom.xml)
- [docker-compose.yml](file://docker-compose.yml)

## 核心组件
- 传输与会话（mcp-runtime）
  - SSE传输、会话注册与共享、请求处理器
  - 与Redis集成用于跨实例会话与状态共享
- 安全与策略（mcp-security）
  - API Key认证过滤器、响应式认证管理器
  - 策略评估器（IP白名单、时窗、速率限制）
- 工具注册与执行（mcp-registry）
  - 工具定义构建、执行处理器、集群同步发布/监听
- 适配器（mcp-adapter）
  - HTTP上游客户端、原生MCP工具处理器
- 存储（mcp-storage）
  - R2DBC实体与仓库，支持工具、策略、集合、日志等数据模型
- 管理控制台（mcp-admin）
  - 工具、策略、集合、API Key等的CRUD与导入导出
- 通用能力（mcp-common）
  - 全局异常、加密/哈希工具、WebClient配置、Actuator配置、安全上下文

章节来源
- [mcp-runtime/pom.xml](file://mcp-runtime/pom.xml)
- [mcp-security/pom.xml](file://mcp-security/pom.xml)
- [mcp-registry/pom.xml](file://mcp-registry/pom.xml)
- [mcp-adapter/pom.xml](file://mcp-adapter/pom.xml)
- [mcp-storage/pom.xml](file://mcp-storage/pom.xml)
- [mcp-admin/pom.xml](file://mcp-admin/pom.xml)
- [mcp-common/pom.xml](file://mcp-common/pom.xml)

## 架构总览
下图展示了解耦后的SDK边界与各模块交互关系。SDK位于运行时之上，通过传输层暴露统一接口；安全、存储、注册、适配器均以端口/服务形式被SDK与运行时使用。

```mermaid
graph TB
CLIENT["客户端"]
SDK["MCP SDK(解耦层)"]
TRANSPORT["传输层(SSE/HTTP)"]
AUTH["安全认证(API Key/策略)"]
REG["工具注册与发现"]
STORE["存储(R2DBC)"]
CACHE["缓存/会话(Redis)"]
ADAPT["适配器(HTTP/原生)"]
CLIENT --> SDK
SDK --> TRANSPORT
SDK --> AUTH
SDK --> REG
REG --> STORE
REG --> CACHE
SDK --> ADAPT
TRANSPORT --> CACHE
```

图表来源
- [mcp-runtime/pom.xml](file://mcp-runtime/pom.xml)
- [mcp-security/pom.xml](file://mcp-security/pom.xml)
- [mcp-registry/pom.xml](file://mcp-registry/pom.xml)
- [mcp-storage/pom.xml](file://mcp-storage/pom.xml)
- [mcp-adapter/pom.xml](file://mcp-adapter/pom.xml)

## 详细组件分析

### 传输与会话（mcp-runtime）
- 职责
  - 提供SSE传输通道，维护会话生命周期
  - 将请求路由到工具执行处理器
  - 通过Redis共享会话元数据，支撑横向扩展
- 关键流程
  - 客户端建立SSE连接
  - 请求进入处理器，解析并校验上下文
  - 根据工具ID查找执行处理器并执行
  - 结果回写至SSE通道

```mermaid
sequenceDiagram
participant C as "客户端"
participant T as "传输控制器"
participant P as "请求处理器"
participant S as "会话管理器"
participant R as "工具执行处理器"
C->>T : "建立SSE连接"
T-->>C : "返回事件流"
C->>P : "发送工具调用请求"
P->>S : "获取/更新会话元数据"
S-->>P : "会话上下文"
P->>R : "执行工具"
R-->>P : "执行结果"
P-->>C : "推送结果事件"
```

图表来源
- [mcp-runtime/pom.xml](file://mcp-runtime/pom.xml)

章节来源
- [mcp-runtime/pom.xml](file://mcp-runtime/pom.xml)

### 安全与策略（mcp-security）
- 职责
  - API Key认证过滤器与响应式认证管理器
  - 策略评估器（IP白名单、时窗、速率限制）
  - 基于Redis的策略计数与缓存
- 关键流程
  - 请求进入过滤器，提取并验证API Key
  - 策略评估器依次执行各策略
  - 失败则拒绝，成功则放行并记录上下文

```mermaid
flowchart TD
Start(["请求进入"]) --> Extract["提取API Key与上下文"]
Extract --> Validate{"API Key有效?"}
Validate --> |否| Deny["拒绝访问"]
Evaluate["策略评估(IP/时窗/限流)"] --> EvalResult{"全部通过?"}
EvalResult --> |否| Deny
EvalResult --> |是| Allow["放行并记录上下文"]
Deny --> End(["结束"])
Allow --> End
```

图表来源
- [mcp-security/pom.xml](file://mcp-security/pom.xml)

章节来源
- [mcp-security/pom.xml](file://mcp-security/pom.xml)

### 工具注册与执行（mcp-registry）
- 职责
  - 工具定义构建与注册
  - 工具执行处理器调度
  - 集群内工具变更同步（发布/监听）
- 关键流程
  - 管理端创建/更新工具定义
  - 存储持久化后触发注册
  - 集群节点订阅变更并刷新本地注册表
  - 运行时根据工具ID选择处理器执行

```mermaid
sequenceDiagram
participant Admin as "管理控制台"
participant Store as "存储层"
participant Reg as "注册服务"
participant Pub as "集群同步发布者"
participant Sub as "集群同步监听者"
Admin->>Store : "保存工具定义"
Store-->>Reg : "通知注册"
Reg->>Pub : "发布变更消息"
Pub-->>Sub : "广播变更"
Sub-->>Reg : "刷新本地注册表"
```

图表来源
- [mcp-registry/pom.xml](file://mcp-registry/pom.xml)

章节来源
- [mcp-registry/pom.xml](file://mcp-registry/pom.xml)

### 适配器（mcp-adapter）
- 职责
  - HTTP上游客户端封装
  - 原生MCP工具处理器适配
- 关键点
  - 与运行时解耦，仅依赖通用工具与安全上下文
  - 错误映射与重试策略可配置

章节来源
- [mcp-adapter/pom.xml](file://mcp-adapter/pom.xml)

### 存储（mcp-storage）
- 职责
  - R2DBC实体与仓库定义
  - 数据库迁移脚本
- 关键点
  - 工具、策略、集合、日志等实体建模
  - 支持异步非阻塞访问

章节来源
- [mcp-storage/pom.xml](file://mcp-storage/pom.xml)

### 管理控制台（mcp-admin）
- 职责
  - 工具、策略、集合、API Key的CRUD
  - OpenAPI导入与转换
- 关键点
  - DTO与转换器分离业务逻辑
  - 模板与静态资源集中管理

章节来源
- [mcp-admin/pom.xml](file://mcp-admin/pom.xml)

### 通用能力（mcp-common）
- 职责
  - 全局异常处理、加密/哈希工具、WebClient配置、Actuator配置、安全上下文
- 关键点
  - 为其他模块提供稳定基础能力

章节来源
- [mcp-common/pom.xml](file://mcp-common/pom.xml)

## 依赖分析
- 模块耦合关系
  - mcp-gateway-app依赖runtime、security、registry、adapter、admin
  - runtime依赖common、security、registry、storage
  - registry依赖storage与redis（通过配置）
  - security依赖common与redis
  - adapter依赖common
  - admin依赖storage、security、registry
- 外部依赖
  - R2DBC与数据库
  - Redis（会话、缓存、集群同步）
  - Web框架（SSE、响应式）

```mermaid
graph LR
APP["mcp-gateway-app"] --> RT["mcp-runtime"]
APP --> SEC["mcp-security"]
APP --> REG["mcp-registry"]
APP --> AD["mcp-adapter"]
APP --> ADM["mcp-admin"]
RT --> COM["mcp-common"]
RT --> SEC
RT --> REG
RT --> ST["mcp-storage"]
REG --> ST
SEC --> COM
AD --> COM
ADM --> ST
ADM --> SEC
ADM --> REG
```

图表来源
- [pom.xml](file://pom.xml)

章节来源
- [pom.xml](file://pom.xml)

## 性能考虑
- 传输与会话
  - 使用SSE减少轮询开销
  - 会话状态落Redis，避免内存膨胀
- 安全策略
  - 策略评估尽量无状态，计数与阈值使用Redis
  - 热点Key注意过期与分片
- 工具执行
  - 上游HTTP调用需设置超时与重试上限
  - 批量注册与增量同步降低网络抖动影响
- 存储
  - R2DBC异步非阻塞，避免线程阻塞
  - 合理索引与分页查询

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见问题定位
  - 认证失败：检查API Key有效性、策略评估结果、Redis连通性
  - 会话丢失：确认Redis可用、会话键空间是否清理
  - 工具未找到：核对注册表同步、存储一致性
  - 上游调用失败：检查超时、重试、熔断配置
- 建议步骤
  - 查看Actuator指标与健康检查
  - 启用调试日志，聚焦过滤器与处理器链路
  - 检查Redis与数据库连接池状态

[本节为通用指导，不直接分析具体文件]

## 结论
通过将MCP SDK置于清晰的解耦层，并以传输、安全、注册、适配器、存储等模块作为可插拔能力，项目具备更强的可演进性与可测试性。建议在后续迭代中持续完善SDK接口契约、增强策略的可观测性，并优化集群同步的一致性与时延。

[本节为总结，不直接分析具体文件]

## 附录
- 相关设计文档
  - [MCP_Gateway_系统实现方案.md](file://docs/MCP_Gateway_系统实现方案.md)
  - [MCP_SDK_解耦实施计划.md](file://docs/MCP_SDK_解耦实施计划.md)

章节来源
- [docs/MCP_Gateway_系统实现方案.md](file://docs/MCP_Gateway_系统实现方案.md)
- [docs/MCP_SDK_解耦实施计划.md](file://docs/MCP_SDK_解耦实施计划.md)