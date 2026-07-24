# 监控与健康检查API

<cite>
**本文引用的文件**   
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [pom.xml](file://pom.xml)
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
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
本文件面向运维与平台工程团队，系统化说明本项目的监控与健康检查能力。内容覆盖：
- Spring Actuator 暴露的健康检查端点（应用状态、数据库连接、Redis 连接、集群状态等）
- 自定义监控端点的设计与实现要点（性能指标、调用统计、错误率等业务指标）
- 监控数据的获取方式、数据格式与查询参数
- 监控仪表板集成指南（Prometheus、Grafana）
- 告警规则建议与故障排查指引

## 项目结构
本项目采用分层组织方式，监控相关配置集中在 config 包与 resources 下的配置文件；健康检查由 Spring Boot Actuator 提供，结合 R2DBC、Redis 等外部依赖的自动健康指示器；业务侧通过日志仓储与可观测性配置支撑自定义指标采集。

```mermaid
graph TB
subgraph "应用"
APP["McpGatewayApplication"]
ACTUATOR["Actuator 配置<br/>ActuatorConfig"]
RESILIENCE["弹性策略配置<br/>ResilienceConfig"]
CACHE["缓存配置<br/>CacheConfig"]
R2DBC["R2DBC 配置<br/>R2dbcConfig"]
CLUSTER_REDIS["集群 Redis 配置<br/>ClusterRedisConfig"]
end
subgraph "外部依赖"
DB["关系型数据库(R2DBC)"]
REDIS["Redis(会话/共享传输)"]
PROMETHEUS["Prometheus 抓取"]
GRAFANA["Grafana 可视化"]
end
APP --> ACTUATOR
ACTUATOR --> R2DBC
ACTUATOR --> CLUSTER_REDIS
ACTUATOR --> CACHE
ACTUATOR --> RESILIENCE
ACTUATOR --> PROMETHEUS
PROMETHEUS --> GRAFANA
```

图表来源
- [McpGatewayApplication.java](file://src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

章节来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [pom.xml](file://pom.xml)

## 核心组件
- Actuator 配置：统一暴露与管理 /actuator 端点，包括 health、info、prometheus 等
- 健康指示器：基于 R2DBC 的数据库健康检查、基于 Redis 的连接健康检查、以及可能的集群状态健康检查
- 指标采集：Micrometer + Prometheus 暴露 /actuator/prometheus 供拉取
- 弹性与容错：Resilience4j 相关指标（熔断、限流、重试等）可通过 Micrometer 暴露
- 缓存指标：Spring Cache 与 Redis 缓存命中/未命中等指标

章节来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [pom.xml](file://pom.xml)

## 架构总览
下图展示了从客户端到 Actuator 端点的请求路径，以及与外部依赖的健康检查交互。

```mermaid
sequenceDiagram
participant Client as "客户端/监控系统"
participant App as "网关应用"
participant Actuator as "Actuator 控制器"
participant Health as "健康指示器集合"
participant DB as "数据库(R2DBC)"
participant Redis as "Redis(集群)"
participant Metrics as "Micrometer/Prometheus"
Client->>App : GET /actuator/health
App->>Actuator : 路由到健康端点
Actuator->>Health : 聚合各健康指示器
Health->>DB : 执行连通性探测
DB-->>Health : 返回健康状态
Health->>Redis : 执行连通性探测
Redis-->>Health : 返回健康状态
Health-->>Actuator : 汇总结果
Actuator-->>Client : JSON 健康报告
Client->>App : GET /actuator/prometheus
App->>Metrics : 导出指标
Metrics-->>Client : 文本格式指标
```

图表来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://src/main/resources/application.yml)

## 详细组件分析

### Actuator 健康检查端点
- 端点列表
  - /actuator/health：聚合健康状态，包含应用、数据库、Redis、集群等子项
  - /actuator/health/group/*：按组聚合（如 readiness/liveness），便于编排探针
  - /actuator/info：应用元信息（版本、构建信息等，取决于 info 配置）
  - /actuator/prometheus：Micrometer 导出的指标，供 Prometheus 抓取
- 访问控制
  - 默认需安全保护，建议在生产环境启用认证与最小权限访问
- 输出格式
  - JSON：标准健康报告，包含 status、details 等字段
  - Text：Prometheus 指标为文本格式，键值对形式

章节来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

### 数据库健康检查（R2DBC）
- 健康指示器
  - 使用 R2DBC 驱动提供的健康指示器进行连通性探测
- 关键行为
  - 探测失败时标记为 DOWN
  - 可配置超时、重试等参数以适配不同网络环境
- 指标关联
  - 连接池、查询延迟等指标可通过 Micrometer 暴露（若启用相应绑定）

章节来源
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [application.yml](file://src/main/resources/application.yml)

### Redis 健康检查（含集群）
- 健康指示器
  - 使用 Redis 健康指示器进行连通性探测
  - 支持单机与集群模式，依据 ClusterRedisConfig 的配置选择
- 关键行为
  - 探测失败时标记为 DOWN
  - 可配置超时、密码、SSL 等参数
- 指标关联
  - 连接数、命令耗时、命中率等指标可通过 Micrometer 暴露（若启用相应绑定）

章节来源
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://src/main/resources/application.yml)

### 弹性与容错指标（Resilience4j）
- 指标范围
  - 熔断器状态、限流计数、重试次数、舱壁线程池使用率等
- 暴露方式
  - 通过 Micrometer 绑定 Resilience4j 指标，并在 /actuator/prometheus 暴露
- 使用建议
  - 在 Grafana 中建立仪表盘展示关键阈值与趋势

章节来源
- [ResilienceConfig.java](file://src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [application.yml](file://src/main/resources/application.yml)

### 缓存指标（Spring Cache/Redis）
- 指标范围
  - 缓存命中/未命中、加载时间、驱逐数量等
- 暴露方式
  - 通过 Micrometer 绑定缓存指标，并在 /actuator/prometheus 暴露

章节来源
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [application.yml](file://src/main/resources/application.yml)

### 自定义监控端点（设计建议）
- 目标
  - 暴露业务关键指标：工具调用成功率、P95/P99 延迟、错误率、队列积压等
- 实现思路
  - 使用 Micrometer Counter/Gauge/Histogram 记录指标
  - 将指标注册到 MeterRegistry，并通过 /actuator/prometheus 暴露
  - 可选：提供轻量级 /actuator/custom 端点用于快速查看摘要（注意鉴权）
- 数据来源
  - 可从 ToolInvocationLogRepository 聚合调用统计（只读、低开销）

章节来源
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [application.yml](file://src/main/resources/application.yml)

## 依赖分析
- 运行时依赖
  - Spring Boot Actuator：提供健康检查与指标导出
  - Micrometer + Prometheus 绑定：导出指标
  - R2DBC 驱动：数据库健康检查与指标
  - Redis 客户端：连接健康检查与指标
- 配置依赖
  - application.yml 与 application-dev.yml 控制端点开关、敏感信息、指标粒度等

```mermaid
graph LR
POM["pom.xml 依赖声明"] --> ACTUATOR["spring-boot-starter-actuator"]
POM --> MICROMETER["micrometer-registry-prometheus"]
POM --> R2DBC["r2dbc 驱动"]
POM --> REDIS["redis 客户端"]
ACTUATOR --> HEALTH["健康指示器"]
ACTUATOR --> METRICS["指标导出"]
R2DBC --> DB_HEALTH["数据库健康"]
REDIS --> REDIS_HEALTH["Redis 健康"]
```

图表来源
- [pom.xml](file://pom.xml)
- [application.yml](file://src/main/resources/application.yml)

章节来源
- [pom.xml](file://pom.xml)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

## 性能考虑
- 健康检查频率
  - 合理设置 liveness/readiness 探针间隔，避免频繁探测导致抖动
- 指标采样
  - 在高吞吐场景下，适当调整直方图分桶与采样率，降低内存与CPU占用
- 外部依赖探测
  - 为数据库与 Redis 健康检查设置合理的超时与重试，防止雪崩
- 端点安全
  - 生产环境务必启用认证与最小权限，限制 /actuator 访问来源

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 健康检查异常
  - 现象：/actuator/health 返回 DOWN
  - 排查步骤：
    - 检查数据库连接参数与网络连通性
    - 检查 Redis 地址、端口、密码、集群拓扑
    - 查看应用日志中的连接异常堆栈
- 指标缺失或为空
  - 现象：/actuator/prometheus 无预期指标
  - 排查步骤：
    - 确认已引入并启用 Micrometer Prometheus 绑定
    - 检查对应模块是否启用了指标收集（如缓存、Resilience4j）
    - 验证 /actuator/prometheus 可达且未被安全拦截
- 高延迟或抖动
  - 现象：健康检查或指标导出延迟
  - 排查步骤：
    - 检查外部依赖响应时间与连接池配置
    - 评估指标粒度与采样策略，必要时收紧
- 安全与权限
  - 现象：无法访问 /actuator 端点
  - 排查步骤：
    - 检查安全配置与白名单
    - 确认认证凭据与访问来源正确

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [R2dbcConfig.java](file://src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 结论
本项目通过 Spring Boot Actuator 提供了标准化的健康检查与指标导出能力，结合 R2DBC 与 Redis 的健康指示器，能够全面反映应用与关键依赖的运行状况。配合 Micrometer 与 Prometheus，可实现完善的监控与告警体系。建议在生产环境严格管控 /actuator 访问，并根据业务特性定制指标与告警规则。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 监控数据获取方式与格式
- 健康检查
  - 端点：GET /actuator/health
  - 格式：JSON，包含 status 与 details
- 应用信息
  - 端点：GET /actuator/info
  - 格式：JSON，包含应用元信息
- 指标导出
  - 端点：GET /actuator/prometheus
  - 格式：文本，键值对形式，供 Prometheus 抓取

章节来源
- [ActuatorConfig.java](file://src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [application.yml](file://src/main/resources/application.yml)

### 监控仪表板集成指南（Prometheus + Grafana）
- Prometheus 抓取
  - 在 prometheus.yml 中添加 job，指向应用的 /actuator/prometheus
  - 确保网络可达与安全校验通过
- Grafana 可视化
  - 添加 Prometheus 数据源
  - 导入或自建仪表盘，展示健康状态、错误率、延迟分布、缓存命中率、弹性策略状态等
- 示例配置位置
  - 应用侧：application.yml 中 actuator 与 metrics 相关配置
  - 系统侧：Prometheus 抓取配置与 Grafana 仪表盘模板

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

### 告警规则建议
- 健康类
  - 应用健康状态为 DOWN 持续一定时间
  - 数据库/Redis 健康指示器为 DOWN
- 性能类
  - P95/P99 延迟超过阈值
  - 错误率超过阈值
- 容量与资源
  - 连接池使用率过高
  - 缓存命中率过低
- 弹性策略
  - 熔断器打开比例过高
  - 限流触发次数异常增长

[本节为通用建议，不直接分析具体文件]
