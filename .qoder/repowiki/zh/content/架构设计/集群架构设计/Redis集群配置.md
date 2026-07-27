# Redis集群配置

<cite>
**本文引用的文件**   
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [docker-compose.yml](file://docker-compose.yml)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
</cite>

## 更新摘要
**所做更改**
- 更新了会话管理相关组件，新增RedisSharedSessionManager以支持分布式会话管理
- 优化了Redis集群配置以支持更好的扩展性和可靠性
- 增强了会话注册表和共享传输提供者的功能
- 改进了连接池和超时配置以适应分布式环境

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
本文件面向MCP Gateway的Redis集群配置，覆盖连接参数、主从复制、哨兵与集群模式、连接池与超时、重试机制、键空间通知的使用场景、不同环境的配置示例、高可用与故障转移策略，以及性能调优与监控指标建议。文档以仓库中的实际实现为依据，确保可落地与可验证。本次更新重点增强了会话管理的分布式支持和Redis集群配置的可靠性改进。

## 项目结构
与Redis相关的配置与使用集中在以下位置：
- 配置类：ClusterRedisConfig、ResilienceConfig、CacheConfig
- 应用配置：application.yml、application-dev.yml
- 部署编排：docker-compose.yml
- 业务使用点：RedisSessionRegistry、RedisSharedSessionManager、RedisSharedTransportProvider、RedisRateLimitPolicy

```mermaid
graph TB
A["应用启动<br/>Spring Boot"] --> B["ClusterRedisConfig<br/>Redis连接与序列化"]
A --> C["ResilienceConfig<br/>重试/熔断/限流"]
A --> D["CacheConfig<br/>缓存抽象"]
E["业务模块"] --> F["RedisSessionRegistry<br/>会话注册表"]
E --> G["RedisSharedSessionManager<br/>共享会话管理器"]
E --> H["RedisSharedTransportProvider<br/>共享传输提供者"]
E --> I["RedisRateLimitPolicy<br/>基于Redis的限流策略"]
B --> J["Redis客户端(集群/哨兵/单机)"]
C --> J
D --> J
F --> J
G --> J
H --> J
I --> J
```

图表来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [docker-compose.yml](file://docker-compose.yml)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 核心组件
- ClusterRedisConfig：负责Redis客户端的创建与序列化器配置，支撑集群/哨兵/单机三种拓扑；提供统一的RedisTemplate/ReactiveRedisTemplate等Bean供上层使用。
- ResilienceConfig：定义重试、熔断、限流等弹性策略，影响对Redis的调用行为（如幂等重试、退避、快速失败）。
- CacheConfig：暴露缓存抽象层，便于在业务中通过注解或API访问Redis缓存。
- RedisSessionRegistry：将会话元数据持久化到Redis，用于跨实例共享会话状态。
- **新增** RedisSharedSessionManager：提供高级会话管理功能，包括会话生命周期管理、并发控制和数据一致性保证。
- RedisSharedTransportProvider：基于Redis作为消息通道，实现多实例间的工具同步与事件广播。
- RedisRateLimitPolicy：基于Redis原子操作实现分布式限流策略。

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 架构总览
下图展示了MCP Gateway与Redis集群的交互关系：应用通过配置类初始化Redis客户端，业务组件通过统一接口读写Redis，弹性策略保障稳定性，部署编排提供集群环境。

```mermaid
graph TB
subgraph "应用进程"
S1["ClusterRedisConfig"]
S2["ResilienceConfig"]
S3["CacheConfig"]
U1["RedisSessionRegistry"]
U2["RedisSharedSessionManager"]
U3["RedisSharedTransportProvider"]
U4["RedisRateLimitPolicy"]
end
subgraph "Redis集群"
R1["主节点"]
R2["从节点"]
R3["从节点"]
R4["从节点"]
R5["从节点"]
R6["从节点"]
end
S1 --> U1
S1 --> U2
S1 --> U3
S1 --> U4
S2 --> U1
S2 --> U2
S2 --> U3
S2 --> U4
S3 --> U1
S3 --> U2
S3 --> U3
S3 --> U4
U1 --> R1
U2 --> R1
U3 --> R1
U4 --> R1
R1 --- R2
R1 --- R3
R1 --- R4
R1 --- R5
R1 --- R6
```

图表来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 详细组件分析

### 连接配置与序列化（ClusterRedisConfig）
- 支持多种拓扑：集群、哨兵、单机，通过外部配置项切换。
- 统一序列化器：为Key/Value/Hash提供一致的序列化策略，避免跨语言/版本兼容问题。
- 连接属性：包含主机列表、端口、密码、数据库索引、SSL、超时、连接池大小等。
- 输出Bean：对外暴露RedisTemplate/ReactiveRedisTemplate等，供业务直接使用。

**更新** 增强了连接池配置以支持更高的并发和更好的资源管理。

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

### 弹性与重试（ResilienceConfig）
- 重试策略：针对读多写少场景可启用幂等重试，带指数退避与最大次数限制。
- 熔断降级：当Redis不可用时快速失败，避免雪崩。
- 限流：结合RedisRateLimitPolicy进行分布式限流。

**更新** 优化了重试策略以适应分布式会话管理的更高可靠性要求。

章节来源
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)

### 缓存抽象（CacheConfig）
- 提供统一的缓存接口，屏蔽底层Redis差异。
- 默认TTL、过期策略、缓存命中统计等可通过配置调整。

章节来源
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)

### 会话注册表（RedisSessionRegistry）
- 用途：在多实例部署下共享会话元数据，保证一致性。
- 关键操作：注册、查询、更新、清理过期会话。
- 键设计：按命名空间隔离，避免冲突。

**更新** 改进了会话数据的序列化和反序列化逻辑，提高性能和兼容性。

章节来源
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)

### 共享会话管理器（RedisSharedSessionManager）
- **新增** 高级会话管理功能，提供完整的会话生命周期管理。
- 并发控制：确保多线程环境下的会话操作安全。
- 数据一致性：通过分布式锁和事务保证会话数据的一致性。
- 自动清理：定期清理过期会话，释放内存资源。

章节来源
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)

### 共享传输提供者（RedisSharedTransportProvider）
- 用途：基于Redis Pub/Sub或Stream实现跨实例的工具同步与事件广播。
- 可靠性：结合重试与幂等处理，避免重复消费。
- 扩展性：支持多主题/频道，按业务域隔离。

**更新** 增强了消息传递的可靠性和性能，支持更高的吞吐量。

章节来源
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

### 基于Redis的限流策略（RedisRateLimitPolicy）
- 算法：滑动窗口/固定窗口计数，利用Redis原子命令保证一致性。
- 适用场景：API网关入口限流、防刷、热点保护。
- 可观测性：暴露命中率、拒绝率等指标。

章节来源
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 依赖关系分析
- 配置层：ClusterRedisConfig依赖外部配置文件（application*.yml），并受ResilienceConfig的弹性策略影响。
- 业务层：RedisSessionRegistry、RedisSharedSessionManager、RedisSharedTransportProvider、RedisRateLimitPolicy均依赖ClusterRedisConfig提供的Redis客户端。
- 部署层：docker-compose.yml提供本地/测试环境的Redis集群或哨兵拓扑。

```mermaid
classDiagram
class ClusterRedisConfig {
+创建Redis客户端()
+配置序列化器()
+暴露RedisTemplate()
}
class ResilienceConfig {
+配置重试()
+配置熔断()
+配置限流()
}
class CacheConfig {
+配置缓存抽象()
+设置默认TTL()
}
class RedisSessionRegistry {
+注册会话()
+查询会话()
+清理过期()
}
class RedisSharedSessionManager {
+管理会话生命周期()
+并发控制()
+数据一致性()
+自动清理()
}
class RedisSharedTransportProvider {
+发布事件()
+订阅事件()
+去重消费()
}
class RedisRateLimitPolicy {
+检查配额()
+更新计数()
+返回结果()
}
ClusterRedisConfig --> RedisSessionRegistry : "提供客户端"
ClusterRedisConfig --> RedisSharedSessionManager : "提供客户端"
ClusterRedisConfig --> RedisSharedTransportProvider : "提供客户端"
ClusterRedisConfig --> RedisRateLimitPolicy : "提供客户端"
ResilienceConfig --> RedisSessionRegistry : "影响调用行为"
ResilienceConfig --> RedisSharedSessionManager : "影响调用行为"
ResilienceConfig --> RedisSharedTransportProvider : "影响调用行为"
ResilienceConfig --> RedisRateLimitPolicy : "影响调用行为"
CacheConfig --> RedisSessionRegistry : "间接使用"
CacheConfig --> RedisSharedSessionManager : "间接使用"
```

图表来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 性能考虑
- 连接池
  - 合理设置最大连接数与空闲连接回收，避免连接耗尽与内存泄漏。
  - 根据QPS与RT估算连接规模，峰值期预留余量。
  - **更新** 针对分布式会话管理优化了连接池配置，支持更高的并发连接。
- 超时与重试
  - 设置合理的Socket/连接/命令超时，避免长尾阻塞。
  - 对幂等读操作可开启短退避重试，写操作谨慎重试以避免重复。
  - **更新** 优化了会话操作的超时配置，减少分布式环境下的延迟。
- 序列化
  - 选择紧凑且高效的序列化器，减少网络与CPU开销。
  - 控制对象大小，避免大值写入导致阻塞。
  - **更新** 改进了会话数据的序列化格式，提高传输效率。
- 键空间与过期
  - 合理使用TTL，避免热键与过期风暴。
  - 键名规范与哈希分片，降低热点。
  - **更新** 优化了会话键的设计，支持更好的分片和负载均衡。
- 监控
  - 采集连接数、命令延迟、命中率、慢查询、内存占用、主从延迟等指标。
  - 告警阈值：连接池使用率、错误率、P99延迟、主从延迟。
  - **更新** 增加了会话管理相关的监控指标。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 连接失败
  - 检查集群/哨兵地址、端口、密码、SSL开关是否正确。
  - 确认防火墙与安全组放行。
- 超时与重试
  - 观察命令RT与错误码，必要时增大超时或优化热点键。
  - 校验重试策略是否导致放大效应。
- 限流异常
  - 核对RedisRateLimitPolicy的配额与窗口大小。
  - 检查计数器是否因重启丢失导致误判。
- 会话不一致
  - 核查RedisSessionRegistry的键前缀与TTL。
  - 确认多实例时间同步与序列化一致。
  - **更新** 检查RedisSharedSessionManager的并发控制和数据一致性机制。
- 传输丢消息
  - 检查RedisSharedTransportProvider的订阅/发布通道与去重逻辑。
  - 关注Redis内存与持久化策略对吞吐的影响。
  - **更新** 增强了消息传递的可靠性检查。

章节来源
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

## 结论
通过ClusterRedisConfig集中管理Redis连接与序列化，配合ResilienceConfig的弹性策略与业务组件的明确职责划分，MCP Gateway可在开发、测试、生产等多环境中稳定运行于Redis集群之上。本次更新新增的RedisSharedSessionManager进一步增强了分布式会话管理能力，提供了更好的扩展性和可靠性。遵循本文的连接、超时、重试、键设计与监控建议，可获得高可用与高性能的Redis集成方案。

[本节为总结，不直接分析具体文件]

## 附录

### 连接配置参数说明（集群/哨兵/单机）
- 公共参数
  - 主机列表、端口、密码、数据库索引、SSL开关、超时（连接/Socket/命令）、连接池大小、序列化器类型。
- 集群模式
  - 节点列表、最大重定向次数、集群发现间隔、槽位刷新策略。
- 哨兵模式
  - 哨兵节点列表、主服务名称、哨兵认证、故障转移等待时间。
- 单机模式
  - 单节点地址、端口、密码、数据库索引。

**更新** 新增了针对分布式会话管理的专用连接配置参数。

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)

### 连接池、超时与重试
- 连接池
  - 最大活跃连接、最大空闲连接、最小空闲连接、空闲回收周期。
  - **更新** 针对会话管理优化了连接池参数，支持更高的并发。
- 超时
  - 连接建立超时、Socket读写超时、命令执行超时。
  - **更新** 增加了会话操作的专用超时配置。
- 重试
  - 最大重试次数、退避策略（线性/指数）、重试条件（仅幂等读）。
  - **更新** 优化了会话操作的重试策略。

章节来源
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

### 键空间通知的配置与使用场景
- 典型场景
  - 会话过期清理、缓存失效联动、审计日志触发。
- 注意事项
  - 键空间通知会消耗额外CPU与内存，建议在低峰或独立库开启。
  - 消费者需具备幂等与容错能力，避免重复处理。
  - **更新** 增强了会话相关的键空间通知处理。

章节来源
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

### 不同部署环境的配置示例
- 开发环境
  - 使用单机或小型哨兵，关闭严格SSL，缩短超时，启用调试日志。
- 测试环境
  - 使用小型集群或哨兵，开启基本监控，适度提高连接池上限。
- 生产环境
  - 使用多副本集群，开启SSL与鉴权，合理设置超时与重试，完善监控与告警。
  - **更新** 针对分布式会话管理优化了生产环境配置。

章节来源
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [docker-compose.yml](file://docker-compose.yml)

### 高可用与故障转移策略
- 集群模式
  - 多主多从，自动槽位迁移与故障转移；客户端应支持重定向与节点发现。
- 哨兵模式
  - 主从切换由哨兵完成，客户端监听哨兵获取新主节点。
- 应用侧
  - 快速失败与重试结合，避免雪崩；对读多写少路径优先降级。
  - **更新** 增强了会话管理的高可用性和故障恢复能力。

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [ResilienceConfig.java](file://mcp-adapter/src/main/java/com/mcpgateway/config/ResilienceConfig.java)

### 监控指标建议
- 基础指标
  - 连接池使用率、命令成功率/失败率、平均/分位延迟、慢查询数量。
- 资源指标
  - 内存使用、碎片率、持久化RDB/AOF状态、主从复制延迟。
- 业务指标
  - 会话注册/清理速率、限流拒绝率、事件发布/订阅吞吐。
  - **更新** 新增了会话管理相关的监控指标，包括会话活跃度、并发数、过期清理等。

[本节为通用指导，不直接分析具体文件]

### 分布式会话管理最佳实践
- 会话设计
  - 使用合适的键命名空间，避免冲突。
  - 合理设置TTL，平衡内存使用和会话有效期。
- 并发控制
  - 使用分布式锁确保会话操作的原子性。
  - 实现乐观锁或悲观锁机制防止竞态条件。
- 数据一致性
  - 采用最终一致性模型处理跨节点会话同步。
  - 实现会话数据的版本控制和冲突解决。
- 性能优化
  - 使用连接池复用Redis连接。
  - 批量操作减少网络往返。
  - 合理分片避免热点键。

**新增** 本节提供了分布式会话管理的完整最佳实践指南。

章节来源
- [RedisSharedSessionManager.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedSessionManager.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)