# Redis速率限制策略

<cite>
**本文引用的文件**   
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能考量](#性能考量)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本文件围绕基于Redis的速率限制策略，系统性阐述滑动窗口算法的实现原理、Redis数据结构选型、限流配置参数（请求频率、时间窗口大小、限流维度）、集群环境下的分布式一致性与原子性保证、计数器与过期策略、不同限流算法的比较与建议、规则动态调整与热更新机制、统计指标收集与监控，以及多策略组合与优先级处理。文档面向具备一定技术背景的读者，同时兼顾可理解性，便于快速落地与排障。

## 项目结构
本项目采用分层与领域驱动相结合的组织方式，安全策略位于 security/policy 包中，其中包含基于Redis的速率限制策略实现；配置集中在 config 与 resources 下；评估器负责按顺序执行策略并汇总结果。

```mermaid
graph TB
subgraph "安全策略层"
A["SecurityPolicy<br/>策略接口"]
B["RedisRateLimitPolicy<br/>Redis滑动窗口限流"]
C["ReactiveSecurityPolicyEvaluator<br/>策略评估器"]
D["PolicyEvaluationContext<br/>评估上下文"]
E["PolicyResult<br/>评估结果"]
end
subgraph "配置层"
F["ClusterRedisConfig<br/>Redis集群配置"]
G["application.yml<br/>应用配置"]
H["application-dev.yml<br/>开发配置"]
end
A --> B
C --> A
C --> D
C --> E
B --> F
F --> G
F --> H
```

图表来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)

## 核心组件
- 策略接口：定义统一的策略评估契约，供评估器编排调用。
- Redis滑动窗口限流策略：基于Redis实现滑动窗口计数，支持用户级、IP级、全局级等多维限流键空间。
- 策略评估器：按顺序执行策略集合，聚合结果并返回最终决策。
- 评估上下文：承载一次请求的上下文信息（如客户端标识、来源IP、目标资源等），用于生成限流键和记录指标。
- 评估结果：封装策略是否通过、拒绝原因、耗时等元数据。
- Redis集群配置：提供连接池、超时、重试、一致性等关键参数。

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 架构总览
下图展示了从请求进入策略评估到Redis原子计数与结果返回的整体流程。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Eval as "策略评估器"
participant Policy as "限流策略(Redis)"
participant Redis as "Redis集群"
Client->>Eval : "发起鉴权/访问请求"
Eval->>Policy : "evaluate(context)"
Policy->>Redis : "原子递增+设置过期(滑动窗口键)"
Redis-->>Policy : "当前窗口计数/状态"
Policy-->>Eval : "允许/拒绝 + 元数据"
Eval-->>Client : "统一响应(含策略结果)"
```

图表来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 详细组件分析

### 滑动窗口算法与Redis数据结构选择
- 算法要点
  - 滑动窗口：以当前时间为终点，向前回溯固定时间窗口长度，统计窗口内请求数。
  - 原子操作：使用Redis原子命令完成“计数+过期”或“有序集合分数+范围计数”，避免并发竞态。
  - 维度键空间：将限流维度（用户ID、IP、API路径、租户等）编码进Key前缀，形成隔离的命名空间。
- 数据结构建议
  - 简单固定窗口：String计数器+TTL，实现简单但存在边界抖动问题。
  - 精确滑动窗口：ZSet（成员为时间戳，分数为时间戳）+ ZRANGEBYSCORE 统计窗口内数量，配合ZREMRANGEBYSCORE清理过期项。
  - 近似滑动窗口：多个固定窗口桶（如每1s一个String）加权平均，折中精度与开销。
- 复杂度与取舍
  - ZSet方案：每次请求O(logN)+范围扫描，N为窗口内请求数；精度高，适合严格限流。
  - String+TTL：O(1)，实现简单，但跨窗口边界可能瞬时放大。
  - 多桶近似：O(1)~O(B)，B为桶数，精度与性能平衡。

章节来源
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 限流配置参数
- 请求频率：单位时间内的最大允许请求数（如每秒/每分钟）。
- 时间窗口大小：滑动窗口长度（秒/毫秒），决定统计粒度与平滑程度。
- 限流维度：
  - 用户级：以用户标识作为Key维度，保护账号配额。
  - IP级：以来源IP作为Key维度，防止单源滥用。
  - 全局级：以系统或租户为单位的全局配额，保障整体稳定性。
- 键空间设计建议
  - 前缀规范：rl:{维度}:{值}:{资源}
  - 示例维度：uid、ip、api_path、tenant_id
- 配置来源
  - 应用配置文件中定义默认阈值与窗口大小。
  - 运行时可通过管理接口或配置中心覆盖特定维度或资源的阈值。

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 分布式限流与一致性保证
- 原子性
  - 使用Redis原子命令（如INCR/INCRBY、ZADD/ZINCRBY、ZREM等）确保计数与过期在同一原子操作中完成。
  - 若需复杂逻辑，使用Lua脚本在Redis端原子执行，避免网络往返带来的竞态。
- 一致性
  - 集群模式下，同一Key路由到相同节点，保证局部一致性。
  - 合理设置超时与重试，结合幂等与退避策略，降低抖动影响。
- 容错与降级
  - Redis不可用时，可选择放行或拒绝的降级策略，并在评估结果中记录告警。
  - 本地缓存热点阈值，减少配置读取延迟。

章节来源
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 计数器与过期策略
- 计数器
  - 固定窗口：String INCR + EXPIRE/TTL，简单高效。
  - 滑动窗口：ZSET成员=时间戳，分数=时间戳；每次请求ZADD，再ZRANGEBYSCORE统计窗口内数量，必要时ZREMRANGEBYSCORE清理。
- 过期策略
  - TTL自动过期：对固定窗口键设置TTL，避免手动清理。
  - 主动清理：在滑动窗口场景，定期或按需清理过期成员，控制内存增长。
- 原子性要求
  - 计数与过期必须在同一事务或脚本中完成，避免部分成功导致不一致。

章节来源
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 限流算法比较与选择建议
- 固定窗口
  - 优点：实现简单、性能高。
  - 缺点：边界抖动，可能出现短时超阈。
  - 适用：对精度要求不高、追求极致吞吐的场景。
- 滑动窗口（ZSet）
  - 优点：精度高、平滑性好。
  - 缺点：内存占用随请求量增加，计算略重。
  - 适用：严格限流、合规审计、金融类场景。
- 令牌桶/漏桶
  - 优点：平滑突发流量，易于扩展至削峰填谷。
  - 缺点：需要额外状态维护，实现更复杂。
  - 适用：上游服务不稳定、需要平滑输出的网关。
- 选择建议
  - 优先滑动窗口（ZSet）满足严格限流需求。
  - 对性能敏感且可容忍边界抖动的场景，可采用固定窗口或多桶近似。
  - 需要平滑输出时引入令牌桶/漏桶，并与滑动窗口组合使用。

章节来源
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 动态调整与热更新机制
- 配置来源
  - 应用配置文件提供默认阈值与窗口大小。
  - 管理接口或配置中心支持运行时修改特定维度或资源的阈值。
- 生效方式
  - 策略评估器在每次评估时读取最新配置，或通过监听配置变更事件刷新本地缓存。
  - 对于热点维度，采用短TTL的本地缓存，降低配置读取延迟。
- 回滚与灰度
  - 支持按维度灰度发布新阈值，观察指标后再全量切换。
  - 保留历史版本以便快速回滚。

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [application-dev.yml](file://src/main/resources/application-dev.yml)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)

### 统计指标收集与性能监控
- 指标项建议
  - 限流通过率/拒绝率（按维度拆分）
  - 各维度QPS、P99/P95延迟
  - Redis命令耗时分布（INCR、ZADD、ZRANGEBYSCORE等）
  - 错误率（超时、连接失败、脚本执行异常）
- 采集位置
  - 策略评估器在执行前后埋点，记录耗时与结果。
  - 限流策略内部记录Redis交互指标。
- 可视化与告警
  - 对接监控系统（如Prometheus/Grafana），建立看板与告警规则。
  - 针对拒绝率突增、延迟飙升、Redis异常进行即时告警。

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

### 策略组合与优先级处理
- 组合方式
  - 多策略串联：先做IP白名单/黑名单，再做用户级限流，最后做全局限流。
  - 短路策略：任一策略拒绝即终止后续策略执行。
- 优先级
  - 安全相关策略（如黑名单）优先于业务限流策略。
  - 全局限流通常置于末尾，作为兜底保护。
- 结果聚合
  - 评估器汇总各策略结果，返回最终决策与明细。

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 依赖关系分析
```mermaid
classDiagram
class SecurityPolicy {
<<interface>>
+ evaluate(context) PolicyResult
}
class RedisRateLimitPolicy {
+ evaluate(context) PolicyResult
- buildKey(context) String
- atomicIncrement() long
- getWindowCount() long
}
class ReactiveSecurityPolicyEvaluator {
+ evaluate(context) PolicyResult
- executePolicy(policy, context) PolicyResult
}
class PolicyEvaluationContext {
+ getClientId() String
+ getIp() String
+ getResource() String
}
class PolicyResult {
+ isAllowed() boolean
+ getReason() String
+ getLatencyMs() long
}
class ClusterRedisConfig {
+ getClusterNodes() String[]
+ getConnectionTimeout() Duration
+ getCommandTimeout() Duration
}
SecurityPolicy <|.. RedisRateLimitPolicy
ReactiveSecurityPolicyEvaluator --> SecurityPolicy : "调用"
ReactiveSecurityPolicyEvaluator --> PolicyEvaluationContext : "使用"
ReactiveSecurityPolicyEvaluator --> PolicyResult : "返回"
RedisRateLimitPolicy --> ClusterRedisConfig : "依赖"
```

图表来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ClusterRedisConfig.java](file://src/main/java/com/mcpgateway/config/ClusterRedisConfig.java)

## 性能考量
- 原子操作与网络往返
  - 尽量使用Lua脚本将“计数+清理+判断”合并为一次原子执行，减少RTT。
- 内存与清理
  - 滑动窗口ZSet成员随请求量增长，需定期清理过期成员或采用滚动窗口桶。
- 连接池与超时
  - 合理设置连接池大小、命令超时与重试次数，避免雪崩。
- 热点Key
  - 对极高QPS的热点维度，考虑分片或本地预授权+异步上报，降低Redis压力。
- 观测与调优
  - 监控Redis慢查询与命中率，结合业务峰值调整窗口大小与阈值。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见问题
  - 限流误判：检查Key生成逻辑与维度是否正确，确认窗口大小与阈值配置。
  - 高延迟：查看Redis命令耗时与网络延迟，评估是否因ZSet过大导致范围扫描变慢。
  - 集群不一致：确认Key路由一致性，检查超时与重试策略是否导致部分失败。
- 定位步骤
  - 在评估器与限流策略中增加日志，记录Key、阈值、窗口、计数与结果。
  - 使用Redis监控工具查看慢查询与内存占用。
  - 对比不同维度的拒绝率与延迟，识别热点与异常。
- 恢复措施
  - 临时放宽阈值或关闭非关键策略，保障核心链路可用。
  - 启用降级策略（如仅记录不拒绝），逐步恢复。

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)

## 结论
基于Redis的滑动窗口限流能够在分布式环境下提供高精度、强一致的限流能力。通过合理的Redis数据结构选择、原子操作与过期策略、完善的配置管理与监控体系，可实现灵活、稳定、可观测的速率限制。在多策略组合与优先级处理方面，应遵循安全优先、业务次之、全局兜底的原则，并结合实际业务特征进行调优。

[本节为总结性内容，不直接分析具体文件]

## 附录
- 术语
  - 滑动窗口：以当前时间为终点的固定长度时间区间，统计该区间内请求数。
  - 原子操作：不可分割的操作序列，保证中间状态不被其他线程/进程观察到。
  - 热点Key：被大量并发访问的单一Key，可能导致Redis负载不均。
- 最佳实践清单
  - 使用Lua脚本实现原子计数与清理。
  - 为不同维度设计清晰的Key命名规范。
  - 开启慢查询日志与关键指标监控。
  - 对热点维度实施分片或本地预授权策略。
  - 配置合理的超时与重试，避免级联故障。

[本节为补充说明，不直接分析具体文件]
