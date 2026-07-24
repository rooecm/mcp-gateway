# Redis配置

<cite>
**本文引用的文件**   
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
</cite>

## 更新摘要
**变更内容**   
- Redis连接配置已标准化，统一服务器地址为192.168.2.10:6379
- 启用密码认证(123456)，增强系统安全性
- 所有分布式组件（会话管理、共享传输、缓存层、速率限制）均使用统一的Redis连接配置
- 更新了安全配置和部署指南中的相关说明

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能与容量规划](#性能与容量规划)
8. [高可用部署示例](#高可用部署示例)
9. [安全与网络](#安全与网络)
10. [故障转移、持久化与备份恢复](#故障转移持久化与备份恢复)
11. [监控与排障](#监控与排障)
12. [结论](#结论)

## 简介
本文件面向MCP Gateway的Redis使用，提供从单机到集群的完整配置指南。内容覆盖连接池参数、序列化策略、超时设置、缓存与会话存储、分布式锁（限流）等关键场景；并给出主从复制、哨兵模式与集群模式的部署建议，以及连接监控、内存管理、性能调优、密码认证、SSL加密、网络安全、故障转移、数据持久化与备份恢复等运维要点。

**已更新** Redis连接配置已标准化：主机地址192.168.2.10，端口6379，启用密码认证(123456)。此变更影响了会话管理、速率限制和集群同步等所有分布式组件的连接配置，提升了系统的安全性和一致性。

## 项目结构
本项目在配置层通过Spring Boot配置文件与Java配置类共同完成Redis相关能力：
- 应用配置：application.yml、application-dev.yml
- 集群与共享传输：ClusterRedisConfig、RedisSharedTransportProvider
- 会话注册：RedisSessionRegistry
- 缓存抽象：CacheConfig
- 安全限流：RedisRateLimitPolicy

```mermaid
graph TB
A["应用配置<br/>application.yml / application-dev.yml"] --> B["Redis配置类<br/>ClusterRedisConfig"]
B --> C["共享传输提供者<br/>RedisSharedTransportProvider"]
B --> D["会话注册表<br/>RedisSessionRegistry"]
B --> E["缓存配置<br/>CacheConfig"]
B --> F["限流策略<br/>RedisRateLimitPolicy"]
```

图表来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

章节来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 核心组件
- 连接与集群配置
  - ClusterRedisConfig：负责构建Redis客户端连接（含单机/集群）、连接池、序列化器、超时与重试等。
  - application.yml / application-dev.yml：集中声明Redis地址、认证、SSL、连接池、序列化与超时等参数。
- 会话存储
  - RedisSessionRegistry：基于Redis维护会话元数据与状态，支撑跨节点会话一致性。
- 共享传输
  - RedisSharedTransportProvider：以Redis为消息通道，实现多实例间的工具同步与事件广播。
- 缓存抽象
  - CacheConfig：定义缓存命名空间、TTL、序列化策略及失效策略，统一接入Spring Cache。
- 安全限流
  - RedisRateLimitPolicy：利用Redis原子操作实现分布式限流，保障网关稳定性。

**已更新** 所有组件现在都使用标准化的Redis连接配置：主机192.168.2.10:6379，密码123456，确保系统的一致性和安全性。

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 架构总览
下图展示MCP Gateway中Redis在各模块中的角色与交互关系。

```mermaid
graph TB
subgraph "网关进程"
Sess["RedisSessionRegistry<br/>会话注册表"]
Trans["RedisSharedTransportProvider<br/>共享传输"]
Lim["RedisRateLimitPolicy<br/>分布式限流"]
Cfg["CacheConfig<br/>缓存抽象"]
end
subgraph "Redis服务器"
R["Redis 192.168.2.10:6379<br/>密码认证: 123456"]
end
Sess --> R
Trans --> R
Lim --> R
Cfg --> R
```

图表来源
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 详细组件分析

### 连接与集群配置（ClusterRedisConfig）
- 职责
  - 根据配置选择单机或集群模式，创建Redis连接工厂与模板。
  - 配置连接池大小、空闲回收、最大等待时间、超时与重试。
  - 配置序列化器（键/值），确保跨语言与版本兼容。
- 关键参数（来自应用配置）
  - **已更新** 连接信息：主机192.168.2.10、端口6379、数据库索引、密码123456、SSL开关。
  - 连接池：最大活跃连接数、最大空闲连接数、最小空闲连接数、空闲超时。
  - 序列化：键/值序列化器类型（如JSON/字符串）。
  - 超时：连接建立、命令执行、获取连接的超时时间。
- 典型流程
  - 读取application.yml/application-dev.yml中的redis.*属性。
  - 若启用集群，则按集群节点集合初始化集群连接工厂；否则初始化单机连接工厂。
  - 注入序列化器与超时策略，暴露RedisTemplate供业务使用。

**已更新** Redis连接配置已标准化为：主机地址192.168.2.10，端口6379，启用密码认证123456，确保所有组件使用统一的连接参数。

```mermaid
sequenceDiagram
participant App as "应用启动"
participant Cfg as "ClusterRedisConfig"
participant Yml as "application*.yml"
participant RF as "Redis连接工厂"
participant RT as "RedisTemplate"
App->>Cfg : 加载配置
Cfg->>Yml : 读取 redis.* 参数 (host=192.168.2.10, port=6379, password=123456)
alt 集群模式
Cfg->>RF : 创建集群连接工厂
else 单机模式
Cfg->>RF : 创建单机连接工厂
end
Cfg->>RT : 装配序列化器/超时/连接池
RT-->>App : 就绪
```

图表来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)

章节来源
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)

### 会话存储（RedisSessionRegistry）
- 职责
  - 在多实例环境下，将会话元数据持久化至Redis，保证跨节点会话一致性与可观测性。
- 数据结构建议
  - 会话映射：以会话ID为键，存储用户标识、设备信息、过期时间等。
  - 索引集合：以用户ID或设备指纹为键，维护会话ID集合，便于登出与清理。
- 生命周期
  - 登录/鉴权成功后写入；会话刷新时更新TTL；登出或超时时删除。
- 注意事项
  - 合理设置TTL与过期策略，避免热点Key倾斜。
  - 对大对象进行压缩或拆分，控制单Key体积。

**已更新** 会话存储现在连接到标准化的Redis服务器192.168.2.10:6379，使用密码123456进行认证，确保会话数据的安全性。

```mermaid
flowchart TD
Start(["会话事件"]) --> Check{"是否登录/刷新/登出?"}
Check --> |登录| WriteMeta["写入会话元数据到Redis<br/>(192.168.2.10:6379)"]
Check --> |刷新| UpdateTTL["更新TTL/索引"]
Check --> |登出| Remove["删除会话与索引"]
WriteMeta --> End(["完成"])
UpdateTTL --> End
Remove --> End
```

图表来源
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)

章节来源
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)

### 共享传输（RedisSharedTransportProvider）
- 职责
  - 基于Redis发布/订阅或Stream机制，实现多实例间工具清单同步、事件广播等。
- 设计要点
  - 使用独立Channel/Topic隔离不同业务域。
  - 幂等处理与去重，避免重复消费。
  - 背压与限流，防止突发流量打满Redis。

**已更新** 共享传输现在连接到标准化的Redis服务器192.168.2.10:6379，使用密码123456进行认证，确保跨实例通信的安全性。

```mermaid
sequenceDiagram
participant NodeA as "实例A"
participant NodeB as "实例B"
participant Pub as "发布者(本地)"
participant Sub as "订阅者(本地)"
participant R as "Redis 192.168.2.10 : 6379"
NodeA->>Pub : 触发工具变更事件
Pub->>R : 发布消息 (认证 : 123456)
R-->>Sub : 推送消息
Sub->>NodeB : 执行业务同步逻辑
```

图表来源
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

章节来源
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)

### 缓存抽象（CacheConfig）
- 职责
  - 统一配置缓存名称、默认TTL、序列化策略与异常处理。
- 关键策略
  - 键前缀与命名规范，避免冲突。
  - 值序列化采用稳定格式（如JSON），兼容升级。
  - 针对热点Key设置较短TTL与随机抖动，降低雪崩风险。

**已更新** 缓存配置现在连接到标准化的Redis服务器192.168.2.10:6379，使用密码123456进行认证，确保缓存数据的安全性。

```mermaid
classDiagram
class CacheConfig {
+配置缓存名称
+配置默认TTL
+配置序列化器
+配置异常处理
+Redis连接 : 192.168.2.10 : 6379
+密码认证 : 123456
}
```

图表来源
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)

章节来源
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)

### 分布式限流（RedisRateLimitPolicy）
- 职责
  - 基于Redis原子操作实现分布式计数与滑动窗口/固定窗口限流。
- 算法要点
  - 使用INCR+EXPIRE或ZSET实现窗口统计。
  - 失败快速返回，避免阻塞上游请求。
  - 结合本地缓存做粗粒度限流，减少Redis压力。

**已更新** 分布式限流现在连接到标准化的Redis服务器192.168.2.10:6379，使用密码123456进行认证，确保限流数据的准确性和安全性。

```mermaid
flowchart TD
Req(["进入限流"]) --> Key["计算限流键(用户/IP/接口)"]
Key --> Incr["原子自增/窗口更新<br/>(Redis: 192.168.2.10:6379)"]
Incr --> Compare{"超过阈值?"}
Compare --> |是| Deny["拒绝/降级"]
Compare --> |否| Allow["放行"]
Deny --> End(["结束"])
Allow --> End
```

图表来源
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

章节来源
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 依赖关系分析
- 配置驱动：所有Redis行为由application.yml/application-dev.yml驱动，ClusterRedisConfig作为唯一装配点。
- 模块耦合：
  - 会话、传输、限流、缓存均依赖统一的RedisTemplate/连接工厂。
  - 各模块通过独立的Key前缀与命名空间解耦。

**已更新** 所有模块现在都使用相同的标准化Redis连接配置：192.168.2.10:6379，密码123456，确保系统的一致性和安全性。

```mermaid
graph LR
Yml["application*.yml<br/>(host=192.168.2.10, port=6379, password=123456)"] --> Cfg["ClusterRedisConfig"]
Cfg --> Sess["RedisSessionRegistry"]
Cfg --> Trans["RedisSharedTransportProvider"]
Cfg --> Lim["RedisRateLimitPolicy"]
Cfg --> Cch["CacheConfig"]
```

图表来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)

章节来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [RedisSessionRegistry.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSessionRegistry.java)
- [RedisSharedTransportProvider.java](file://mcp-runtime/src/main/java/com/mcpgateway/session/RedisSharedTransportProvider.java)
- [RedisRateLimitPolicy.java](file://mcp-security/src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [CacheConfig.java](file://mcp-security/src/main/java/com/mcpgateway/config/CacheConfig.java)

## 性能与容量规划
- 连接池
  - 根据并发QPS与平均延迟估算最大活跃连接数，预留20%~30%余量。
  - 空闲连接不宜过大，避免占用过多文件描述符。
- 序列化
  - 优先使用紧凑格式（如JSON/MessagePack），避免过度嵌套与超大字段。
  - 对热点Key进行分片或压缩，控制单Key体积。
- 超时与重试
  - 连接超时与命令超时需小于SLA上限，避免长尾放大。
  - 重试需谨慎，配合幂等与退避策略，防止雪崩。
- 内存与淘汰
  - 合理设置maxmemory与淘汰策略（如allkeys-lru/allkeys-lfu），结合业务TTL。
  - 定期观察used_memory、mem_fragmentation_ratio、keyspace_hits/misses等指标。
- 热点与倾斜
  - 对热点Key加随机后缀或分桶，避免单Key成为瓶颈。
  - 读多写少场景考虑本地缓存+短TTL二级缓存。

[本节为通用指导，不直接分析具体文件]

## 高可用部署示例
- 单机模式
  - 适用：开发测试或低负载场景。
  - 关注点：持久化、快照频率、慢日志、内存告警。
- 主从复制
  - 适用：读写分离与容灾。
  - 关注点：主从切换脚本、只读副本路由、复制延迟监控。
- 哨兵模式
  - 适用：自动故障转移。
  - 关注点：哨兵数量（奇数）、quorum配置、通知与告警。
- 集群模式
  - 适用：水平扩展与高吞吐。
  - 关注点：槽位分配、Key分布均匀、跨槽事务限制、客户端集群支持。

```mermaid
graph TB
subgraph "主从复制"
M["Master"] --> S1["Slave1"]
M --> S2["Slave2"]
end
subgraph "哨兵"
Sen1["Sentinel1"]
Sen2["Sentinel2"]
Sen3["Sentinel3"]
Sen1 --- Sen2
Sen2 --- Sen3
Sen3 --- Sen1
end
subgraph "集群"
N1["Node1"]
N2["Node2"]
N3["Node3"]
N4["Node4"]
N5["Node5"]
N6["Node6"]
end
```

[本节为概念性架构图，未直接映射具体源码文件]

## 安全与网络
- 密码认证
  - **已更新** 生产环境已启用密码认证(123456)，在配置中设置用户名/密码。
  - 避免硬编码，建议使用环境变量或密钥管理服务注入。
- SSL/TLS
  - 启用SSL后，配置证书路径与校验策略，确保双向认证按需启用。
  - 注意握手开销与CPU消耗，必要时开启连接复用。
- 网络安全
  - 仅监听内网地址，关闭公网暴露。
  - 使用VPC/安全组/防火墙白名单限制访问源。
  - 对Redis端口与API端口分别隔离。

**已更新** 密码认证已从禁用状态启用，当前配置使用密码123456，所有分布式组件都需要正确的认证配置。

章节来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)

## 故障转移、持久化与备份恢复
- 故障转移
  - 哨兵：自动选举新主，客户端需支持哨兵发现。
  - 集群：槽迁移与节点替换，保持服务连续性。
- 持久化
  - RDB：适合冷备与快速恢复，注意生成间隔与文件大小。
  - AOF：更可靠，建议everysec策略，定期重写。
- 备份与恢复
  - 定期全量备份（RDB/AOF）与增量备份（binlog式思路可通过外部方案）。
  - 演练恢复流程，验证数据一致性与RTO/RPO目标。

[本节为通用运维指导，不直接分析具体文件]

## 监控与排障
- 关键指标
  - 连接数、命令延迟、命中率、内存使用率、碎片率、持久化耗时。
- 常见错误
  - **已更新** 连接超时/拒绝：检查网络、ACL、密码(123456)、SSL证书与连接池上限。
  - OOM：排查大Key与未设置TTL的Key，调整maxmemory与淘汰策略。
  - 主从不一致：检查复制延迟与网络抖动，必要时重建从库。
- 定位手段
  - 慢查询日志、INFO/CLUSTER INFO、KEYS/SCAN谨慎使用。
  - 结合APM与链路追踪，定位热点Key与异常调用链。

**已更新** 连接问题排查时需特别注意新的标准化Redis连接配置：192.168.2.10:6379，密码123456。

章节来源
- [application.yml](file://mcp-gateway-app/src/main/resources/application.yml)
- [application-dev.yml](file://mcp-gateway-app/src/main/resources/application-dev.yml)
- [ClusterRedisConfig.java](file://mcp-registry/src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 结论
通过将连接、序列化、超时、连接池等集中在配置层，并以ClusterRedisConfig统一装配，MCP Gateway实现了灵活的Redis接入能力。在此基础上，会话、共享传输、缓存与限流四大模块各司其职，既保证了功能完备，又具备良好的可扩展性与可观测性。

**已更新** 随着Redis连接配置标准化为192.168.2.10:6379并启用密码认证(123456)，所有分布式组件都需要确保正确的连接配置。生产环境建议结合高可用部署、严格的安全策略与完善的监控告警，持续优化性能与稳定性。