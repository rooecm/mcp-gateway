# Kubernetes云原生部署

<cite>
**本文引用的文件**   
- [pom.xml](file://pom.xml)
- [docker-compose.yml](file://docker-compose.yml)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能与扩缩容](#性能与扩缩容)
8. [发布策略](#发布策略)
9. [存储与配置管理](#存储与配置管理)
10. [外部访问与服务网格](#外部访问与服务网格)
11. [监控、日志与排障](#监控日志与排障)
12. [结论](#结论)
13. [附录：Kubernetes清单与Helm模板示例](#附录kubernetes清单与helm模板示例)

## 简介
本指南面向在Kubernetes上以云原生方式部署MCP Gateway的实践，覆盖Deployment、Service、ConfigMap、Secret、HPA、Ingress、持久化、配置与密钥管理、滚动更新与灰度发布、以及监控与排障等主题。文档同时给出可直接复用的Kubernetes清单片段与Helm图表组织建议，帮助快速落地生产环境。

## 项目结构
MCP Gateway为基于Spring Boot的Java应用，使用响应式栈（WebFlux）与R2DBC访问数据库，支持集群共享会话与工具同步（Redis），并提供管理控制台与安全策略能力。关键资源包括：
- 应用入口与启动类
- 安全与认证过滤器
- 数据源与迁移脚本
- Actuator健康检查端点
- Redis集群配置
- 构建产物与容器编排参考

```mermaid
graph TB
A["应用入口<br/>McpGatewayApplication"] --> B["安全配置<br/>SecurityConfig"]
A --> C["Actuator配置<br/>ActuatorConfig"]
A --> D["R2DBC配置<br/>R2dbcConfig"]
A --> E["Redis集群配置<br/>ClusterRedisConfig"]
A --> F["弹性与重试配置<br/>ResilienceConfig"]
B --> G["API Key认证过滤器<br/>ApiKeyAuthWebFilter"]
G --> H["认证管理器<br/>ApiKeyReactiveAuthenticationManager"]
D --> I["数据库迁移脚本<br/>V1/V2 SQL"]
```

图示来源
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)

章节来源
- [pom.xml](file://pom.xml)
- [docker-compose.yml](file://docker-compose.yml)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)

## 核心组件
- 应用入口与生命周期
  - 主启动类负责扫描包与装配组件，作为Kubernetes就绪/存活探针的目标进程。
- 安全与认证
  - 全局安全配置定义路由保护策略；API Key过滤器对请求进行鉴权；认证管理器实现响应式认证流程。
- 可观测性
  - Actuator暴露健康与指标端点，便于Kubernetes探针与监控系统采集。
- 数据访问
  - R2DBC配置连接关系型数据库；Flyway迁移脚本初始化结构与种子数据。
- 集群与会话
  - Redis集群配置用于跨实例共享会话与工具同步，支撑水平扩展。
- 弹性与韧性
  - 重试、熔断、限流等配置保障对外部依赖的鲁棒性。

章节来源
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)

## 架构总览
下图展示MCP Gateway在Kubernetes中的典型部署拓扑：Ingress将外部流量引入Service，Service转发到多副本Pod；Pod通过ConfigMap/Secret获取配置与凭据，访问数据库与Redis；Prometheus抓取指标，日志统一收集。

```mermaid
graph TB
subgraph "外部"
U["客户端"]
P["Prometheus"]
L["日志收集器"]
end
subgraph "Kubernetes"
ING["Ingress"]
SVC["Service"]
DEP["Deployment(多副本)"]
CM["ConfigMap"]
SEC["Secret"]
DB["数据库(PVC)"]
REDIS["Redis集群"]
MON["监控/告警"]
end
U --> ING --> SVC --> DEP
DEP --> CM
DEP --> SEC
DEP --> DB
DEP --> REDIS
DEP --> P
DEP --> L
P --> MON
```

图示来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 详细组件分析

### 安全与认证链路
API Key认证流程由过滤器与认证管理器协作完成，结合安全配置对受保护路径进行拦截与授权。

```mermaid
sequenceDiagram
participant C as "客户端"
participant I as "Ingress"
participant S as "Service"
participant P as "Pod(网关)"
participant F as "ApiKeyAuthWebFilter"
participant M as "认证管理器"
participant DB as "数据库"
C->>I : HTTP 请求
I->>S : 转发
S->>P : 路由到实例
P->>F : 进入认证过滤器
F->>M : 校验API Key
M->>DB : 查询Key/策略
DB-->>M : 返回结果
M-->>F : 认证成功/失败
F-->>C : 放行或拒绝
```

图示来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

### 数据访问与迁移
应用通过R2DBC访问数据库，启动时执行Flyway迁移脚本创建表结构与初始数据。

```mermaid
flowchart TD
Start(["应用启动"]) --> CheckMigration["检测是否需要迁移"]
CheckMigration --> |需要| RunV1["执行 V1 初始化脚本"]
RunV1 --> RunV2["执行 V2 种子数据"]
CheckMigration --> |不需要| Ready["标记就绪"]
RunV2 --> Ready
Ready --> End(["服务可用"])
```

图示来源
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)

章节来源
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)

### 集群与会话共享
通过Redis集群配置实现跨实例会话与工具同步，确保水平扩展下的状态一致性。

```mermaid
classDiagram
class ClusterRedisConfig {
+配置连接参数
+提供共享会话/同步通道
}
class SessionMetadata {
+会话元数据
}
class ClusterToolSyncPublisher {
+发布工具变更事件
}
class ClusterToolSyncListener {
+监听并同步工具变更
}
ClusterRedisConfig --> SessionMetadata : "读写"
ClusterRedisConfig --> ClusterToolSyncPublisher : "使用"
ClusterRedisConfig --> ClusterToolSyncListener : "使用"
```

图示来源
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [SessionMetadata.java](file://src/main/java/com/mcpgateway/cluster/SessionMetadata.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)

章节来源
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [SessionMetadata.java](file://src/main/java/com/mcpgateway/cluster/SessionMetadata.java)
- [ClusterToolSyncPublisher.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncPublisher.java)
- [ClusterToolSyncListener.java](file://src/main/java/com/mcpgateway/cluster/ClusterToolSyncListener.java)

## 依赖关系分析
- 外部依赖
  - 数据库：通过R2DBC连接，需持久卷与备份策略。
  - Redis：集群模式，用于会话与工具同步。
  - 指标与日志：Prometheus与日志收集系统。
- 内部耦合
  - 安全模块与认证管理器强耦合，过滤器前置校验。
  - 配置中心与密钥管理通过ConfigMap/Secret注入。

```mermaid
graph LR
App["MCP Gateway"] --> DB["数据库(R2DBC)"]
App --> Redis["Redis集群"]
App --> K8sCfg["K8s ConfigMap/Secret"]
App --> Mon["Prometheus/日志"]
```

图示来源
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)

章节来源
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)

## 性能与扩缩容
- 水平自动扩缩容（HPA）
  - 基于CPU/内存或自定义指标（如QPS、延迟）触发扩缩容。
  - 建议设置合理的requests/limits，避免过度预留导致节点碎片化。
- 资源限制与请求
  - requests：保证调度与配额的最小资源。
  - limits：防止单Pod占用过多资源影响邻居。
- 连接池与超时
  - 合理配置数据库与Redis连接池大小、超时与重试次数，避免雪崩。
- 亲和性与反亲和
  - 使用podAntiAffinity分散副本至不同节点，提升可用性。
- 优雅停机
  - 启用优雅终止，确保在滚动更新期间不中断活跃请求。

[本节为通用指导，无需源码引用]

## 发布策略
- 滚动更新
  - 逐步替换旧版本Pod，保持最小可用副本数，支持回滚。
- 蓝绿部署
  - 并行运行两套环境，切换Service指向新版本，快速回切。
- 金丝雀发布
  - 小流量先切到新实例，观察指标后全量发布。
- 注意事项
  - 数据库迁移需向前兼容，避免破坏旧版本。
  - 配置与密钥变更应通过ConfigMap/Secret热更新或重启生效。

[本节为通用指导，无需源码引用]

## 存储与配置管理
- 持久化存储
  - 数据库使用有状态存储（PVC），配置快照与备份策略。
  - 本地缓存仅用于临时加速，不应作为唯一数据源。
- 配置管理
  - 使用ConfigMap存放非敏感配置，按环境拆分（dev/stage/prod）。
  - 使用Secret管理敏感信息（数据库密码、API Key、Redis凭据）。
- 密钥轮换
  - 定期轮换密钥，采用双写过渡期，确保平滑切换。
- 环境变量与挂载
  - 优先通过环境变量注入，必要时以只读卷挂载配置文件。

[本节为通用指导，无需源码引用]

## 外部访问与服务网格
- Ingress控制器
  - 配置域名、TLS证书、路径规则与超时。
  - 开启WAF/限流/鉴权插件（根据控制器能力）。
- 服务网格集成
  - 启用mTLS、流量镜像、熔断与重试策略。
  - 通过Sidecar代理实现零侵入的可观测性与治理。
- 外部DNS与负载均衡
  - 使用外部DNS记录与云厂商LB，结合健康检查与故障转移。

[本节为通用指导，无需源码引用]

## 监控、日志与排障
- 健康检查
  - 使用Liveness/Readiness探针对接Actuator端点，确保Pod状态正确。
- 指标采集
  - Prometheus抓取JVM与应用指标，Grafana可视化展示。
- 日志收集
  - 输出结构化JSON日志，集中收集到ELK/Loki，建立索引与告警。
- 常见排障
  - 查看Pod事件与描述，定位调度与启动问题。
  - 检查数据库与Redis连通性、权限与网络策略。
  - 分析慢查询与连接池耗尽原因，调整资源与超时。

[本节为通用指导，无需源码引用]

## 结论
通过在Kubernetes中采用标准工作负载、声明式配置与自动化扩缩容，MCP Gateway可实现高可用、易运维的云原生部署。配合完善的监控与发布策略，可在保证稳定性的前提下持续交付新功能。

[本节为总结，无需源码引用]

## 附录：Kubernetes清单与Helm模板示例

说明：以下为可直接复用的清单片段与Helm组织建议，请结合实际环境与合规要求调整。

- Deployment
  - 包含容器镜像、端口、探针、资源限制、亲和性、优雅停机与滚动更新策略。
  - 通过环境变量或卷挂载注入配置与密钥。
- Service
  - 暴露TCP端口，类型可选ClusterIP/NodePort/LoadBalancer。
- ConfigMap
  - 存放非敏感配置项，按环境拆分。
- Secret
  - 存放敏感信息，建议使用KMS加密与RBAC最小权限。
- HPA
  - 基于CPU/内存或自定义指标自动扩缩容。
- Ingress
  - 配置域名、TLS、路径与控制器注解。
- PVC
  - 为数据库提供持久卷，选择合适存储类与容量。
- Helm图表结构
  - charts/mcp-gateway/
    - Chart.yaml
    - values.yaml
    - templates/deployment.yaml
    - templates/service.yaml
    - templates/configmap.yaml
    - templates/secret.yaml
    - templates/hpa.yaml
    - templates/ingress.yaml
    - templates/pvc.yaml
  - values.yaml中定义镜像、副本数、资源、探针、Ingress域名、存储类等可配置项。

[本节为模板建议，无需源码引用]
