# Docker容器化部署

<cite>
**本文引用的文件**   
- [docker-compose.yml](file://docker-compose.yml)
- [pom.xml](file://pom.xml)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [McpGatewayApplication.java](file://mcp-gateway-app/src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [SecurityConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [V1__init_schema.sql](file://mcp-storage/src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://mcp-storage/src/main/resources/db/migration/V2__seed_data.sql)
</cite>

## 更新摘要
**所做更改**   
- 更新了容器编排部分，反映新增的MySQL服务配置
- 修改了数据库连接配置说明，从H2切换到远程MySQL
- 更新了架构图以反映新的MySQL依赖关系
- 增强了故障排查指南中的数据库连接问题部分

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能与镜像优化](#性能与镜像优化)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本指南面向MCP Gateway的Docker容器化部署，覆盖镜像构建、多阶段构建与体积优化、基于docker-compose的服务编排（应用、MySQL、Redis等）、环境变量与数据卷挂载、网络与安全、集群扩展与服务发现、负载均衡、监控与健康检查、日志收集以及运维最佳实践和排障方法。文档同时结合仓库中现有的配置与代码结构，给出可落地的部署方案与注意事项。

**更新** 现在支持MySQL作为主要数据库后端，替代了之前的H2内存数据库。

## 项目结构
仓库采用Spring Boot + R2DBC + Flyway的典型后端结构，并包含用于容器编排的docker-compose配置文件。关键路径包括：
- 应用入口与配置：mcp-gateway-app/src/main/java/com/mcpgateway/McpGatewayApplication.java、mcp-gateway-app/src/main/resources/application*.yml
- 运行时配置类：各模块config/*（如Actuator、R2DBC、Redis集群、安全等）
- 数据库迁移脚本：mcp-storage/src/main/resources/db/migration/V*.sql
- 容器编排：docker-compose.yml
- 构建描述：pom.xml

```mermaid
graph TB
A["应用服务<br/>McpGatewayApplication"] --> B["Web层<br/>Controllers & Filters"]
A --> C["网关与工具执行<br/>MCP Tool Handlers"]
A --> D["安全策略与鉴权<br/>Security & Policy"]
A --> E["缓存与会话<br/>Redis / Cluster Redis"]
A --> F["持久化存储<br/>R2DBC + MySQL"]
A --> G["监控端点<br/>Actuator"]
H["外部依赖"] --> E
H --> F
```

图表来源
- [McpGatewayApplication.java](file://mcp-gateway-app/src/main/java/com/mcpgateway/McpGatewayApplication.java)
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [SecurityConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/SecurityConfig.java)

章节来源
- [docker-compose.yml](file://docker-compose.yml)
- [pom.xml](file://pom.xml)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [McpGatewayApplication.java](file://mcp-gateway-app/src/main/java/com/mcpgateway/McpGatewayApplication.java)

## 核心组件
- 应用启动与装配：通过主类完成自动装配与路由注册，暴露HTTP接口与MCP工具能力。
- 监控与健康检查：Actuator提供健康、指标与运行态信息；可通过配置控制端点暴露范围。
- 安全与策略：统一鉴权、访问策略与限流策略，支持IP白名单、时间窗口、Redis速率限制等。
- 会话与集群：基于Redis的会话注册与共享传输提供者，支撑多实例横向扩展。
- 数据访问：R2DBC连接MySQL，Flyway负责DDL/DML迁移。
- 外部依赖：MySQL（持久化）、Redis（缓存/会话/限流）。

**更新** 数据库后端已从H2内存数据库切换为MySQL，提供更好的持久化和生产环境支持。

章节来源
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [SecurityConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/SecurityConfig.java)

## 架构总览
下图展示容器化后的整体架构：应用服务通过Docker Compose编排，依赖MySQL与Redis；对外暴露HTTP端口，内部通过Docker网络互通；管理端与API端点由同一应用承载，可通过反向代理或Ingress进行统一入口与负载均衡。

```mermaid
graph TB
subgraph "宿主机"
subgraph "Docker网络"
GW["应用服务<br/>MCP Gateway"]
MYSQL["数据库<br/>MySQL"]
RD["缓存与会话<br/>Redis"]
end
LB["负载均衡/反向代理<br/>可选"]
end
Client["客户端"] --> LB --> GW
GW --> MYSQL
GW --> RD
```

**更新** 架构图已更新以反映MySQL作为主要数据库后端。

图表来源
- [docker-compose.yml](file://docker-compose.yml)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)

## 详细组件分析

### 容器编排与服务定义（docker-compose）
- 应用服务：基于Spring Boot的可执行JAR运行，映射HTTP端口，挂载必要配置或静态资源（按需），设置环境变量以适配不同环境。
- **MySQL服务**：使用官方MySQL镜像，通过数据卷持久化MySQL数据目录，初始化密码与数据库名通过环境变量注入，端口映射到宿主机以便外部访问。
- Redis服务：使用官方Redis镜像，通过数据卷持久化Redis数据目录，暴露默认端口供应用访问。
- 网络：默认bridge网络，服务间通过服务名解析访问。
- 依赖声明：应用服务depends_on确保启动顺序（注意：仅保证容器启动顺序，不保证服务就绪）。

**更新** 新增了MySQL服务配置，包含端口映射和持久卷配置，替代了之前的H2内存数据库。

建议补充：
- 为MySQL、Redis添加健康检查，避免应用过早连接失败。
- 为应用服务增加健康检查，配合编排系统实现自愈。
- 将敏感信息放入.env文件或密钥管理系统，避免硬编码。

章节来源
- [docker-compose.yml](file://docker-compose.yml)

### 应用配置与环境变量（application*.yml）
- 通用配置：application.yml定义基础行为（如端口、时区、JVM参数等）。
- 开发环境：application-dev.yml覆盖开发相关配置（如调试开关、日志级别、本地DB/Redis地址等）。
- 容器化建议：
  - 通过环境变量覆盖关键配置项（如MySQL连接URL、用户名、密码、Redis地址、Actuator端点开关等）。
  - 使用Spring Profile区分环境（dev/prod），在Compose中通过environment或env_file注入。
  - 对敏感字段使用Secrets或外部配置中心。

**更新** 数据库连接配置已从H2切换到MySQL，需要配置MySQL连接字符串和相关参数。

章节来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)

### 监控与健康检查（Actuator）
- Actuator端点：提供健康、指标、线程、内存、请求统计等信息，便于容器编排系统与外部监控系统采集。
- 安全建议：生产环境仅暴露必要端点，并通过网络隔离或认证保护。
- 健康检查：
  - 应用级：自定义HealthIndicator，校验下游依赖（MySQL、Redis）可用性。
  - 编排级：在docker-compose中对各服务定义healthcheck，返回成功状态码。

章节来源
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)

### 数据库与迁移（R2DBC + Flyway）
- 连接方式：R2DBC驱动连接MySQL，需配置连接池、超时、重试等参数。
- 迁移脚本：Flyway自动执行db/migration下的SQL脚本，确保版本一致性与幂等性。
- 数据持久化：通过Docker Volume挂载MySQL数据目录，保障重启后数据不丢失。
- 初始化数据：V2种子脚本用于初始数据填充，建议在首次部署时启用，后续升级谨慎处理。

**更新** 数据库后端已从H2切换到MySQL，需要相应的连接配置和数据迁移。

章节来源
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [V1__init_schema.sql](file://mcp-storage/src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://mcp-storage/src/main/resources/db/migration/V2__seed_data.sql)

### 缓存与会话（Redis集群）
- 集群模式：ClusterRedisConfig提供Redis集群连接与会话注册表，支撑多实例共享会话与工具同步。
- 适用场景：多副本部署、水平扩展、跨节点会话一致性。
- 高可用建议：
  - 使用托管Redis或自建哨兵/集群模式。
  - 合理设置连接池、超时与重试策略。
  - 对热点键做分片与过期策略设计。

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

### 安全与策略（Security & Policy）
- 鉴权机制：统一过滤器与认证管理器，支持API Key等认证方式。
- 策略评估：支持IP白名单、时间窗口、Redis限流等策略组合。
- 容器化建议：
  - 最小权限原则：仅开放必要端口。
  - 使用TLS终止于反向代理，应用内走内网明文或mTLS。
  - 将密钥与证书置于Secrets或外部密钥管理服务。

章节来源
- [SecurityConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/SecurityConfig.java)

## 依赖关系分析
- 直接依赖：
  - 应用服务依赖MySQL（持久化）与Redis（缓存/会话/限流）。
  - 应用服务依赖Actuator（监控）。
- 间接依赖：
  - 安全策略依赖Redis（限流计数）。
  - 会话注册与工具同步依赖Redis集群。
- 外部集成：
  - 上游MCP工具调用可能涉及外部HTTP服务，需在防火墙/网络策略中放行。

**更新** 依赖关系已更新，MySQL替代H2成为主要数据库后端。

```mermaid
graph LR
App["应用服务"] --> DB["MySQL"]
App --> Cache["Redis"]
App --> Act["Actuator"]
Sec["安全策略"] --> Cache
Sess["会话注册"] --> Cache
```

图表来源
- [docker-compose.yml](file://docker-compose.yml)
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)

章节来源
- [docker-compose.yml](file://docker-compose.yml)
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)

## 性能与镜像优化
- 多阶段构建（推荐）：
  - 第一阶段：构建Java应用（编译、打包），复用Maven/Gradle缓存层。
  - 第二阶段：仅复制产物到精简运行时镜像（如Alpine或Distroless），减少攻击面与体积。
- 镜像体积优化要点：
  - 使用更小的基础镜像（Alpine/JRE精简版）。
  - 合并RUN指令，清理缓存与临时文件。
  - 利用.dockerignore排除无关文件。
  - 只安装必要的系统包，关闭不必要的服务。
- 构建缓存优化：
  - 分层放置依赖与源码，最大化利用Docker缓存。
  - 固定依赖版本，避免频繁重建。
- JVM调优（容器友好）：
  - 启用容器感知参数（CGroup-aware），合理设置堆大小与GC策略。
  - 根据容器CPU/内存配额调整并行度与连接池大小。
- 运行时优化：
  - 开启连接池与HTTP客户端连接复用。
  - 合理设置超时与重试，避免雪崩。
  - 使用压缩与缓存策略降低带宽与延迟。

[本节为通用指导，无需特定文件引用]

## 故障排查指南
- 启动失败
  - 检查环境变量是否正确注入（数据库URL、用户名、密码、Redis地址等）。
  - 查看容器日志定位异常栈与错误码。
  - 确认依赖服务是否已就绪（健康检查未通过）。
- **数据库连接问题**
  - 验证MySQL服务连通性与端口可达性。
  - 核对用户权限与数据库存在性。
  - 检查Flyway迁移是否成功执行。
  - 确认R2DBC连接配置正确，包括连接池参数。
- Redis连接问题
  - 确认Redis服务状态与密码配置。
  - 集群模式下检查节点列表与拓扑。
  - 观察连接池与超时配置是否合理。
- 安全与鉴权
  - 检查API Key与策略规则是否生效。
  - 确认反向代理与TLS配置正确。
- 监控与诊断
  - 使用Actuator健康与指标端点快速定位瓶颈。
  - 收集容器与宿主机的CPU/内存/IO指标。
  - 集中式日志平台聚合分析。

**更新** 新增了MySQL数据库连接问题的故障排查步骤。

章节来源
- [ActuatorConfig.java](file://mcp-common/src/main/java/com/mcpgateway/config/ActuatorConfig.java)
- [R2dbcConfig.java](file://mcp-storage/src/main/java/com/mcpgateway/config/R2dbcConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 结论
通过Docker与docker-compose，可将MCP Gateway与其依赖服务（MySQL、Redis）进行标准化编排与部署。结合多阶段构建与镜像优化，可获得更小、更安全、更易维护的镜像。在生产环境中，建议引入健康检查、监控告警、集中日志、反向代理与负载均衡，以实现高可用与可观测性。

**更新** 现在支持MySQL作为生产级数据库后端，提供更好的持久化和扩展性。

[本节为总结性内容，无需特定文件引用]

## 附录

### 环境变量清单（示例）
- 应用服务
  - 端口：HTTP监听端口
  - **MySQL**：连接URL、用户名、密码、驱动类型、连接池配置
  - Redis：地址、端口、密码、集群模式开关
  - Actuator：端点开关、访问控制
  - 日志：级别、输出格式、输出目标
- **MySQL服务**
  - 初始数据库名、用户名、密码
  - 时区与字符集
  - 数据存储目录
- Redis服务
  - 密码、持久化开关、最大内存策略

**更新** 新增了MySQL相关的环境变量配置。

[本节为概念性说明，无需特定文件引用]

### 数据卷与网络
- 数据卷
  - **MySQL数据目录持久化**
  - Redis数据目录持久化（可选）
  - 应用日志目录持久化（可选）
- 网络
  - 默认bridge网络，服务间通过服务名通信
  - 生产环境建议使用独立网络与子网划分

**更新** 新增了MySQL数据卷持久化配置。

[本节为概念性说明，无需特定文件引用]

### 集群部署与服务发现
- 多副本部署：通过docker-compose scale或编排平台（Kubernetes）扩容应用实例。
- 服务发现：
  - 单机compose：通过反向代理按轮询或权重分发。
  - Kubernetes：Service+Ingress实现服务发现与负载均衡。
- 会话与工具同步：基于Redis集群实现跨实例共享。

[本节为概念性说明，无需特定文件引用]

### 监控与日志
- 监控
  - Actuator健康与指标端点
  - Prometheus抓取与Grafana可视化
- 日志
  - 容器stdout/stderr输出
  - 集中式日志平台（ELK/Loki）
  - 结构化日志与链路追踪

[本节为概念性说明，无需特定文件引用]