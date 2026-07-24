# IP白名单策略

<cite>
**本文引用的文件**   
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [application.yml](file://src/main/resources/application.yml)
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
7. [性能考量](#性能考量)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本技术文档聚焦于MCP Gateway的IP白名单策略，围绕IpWhitelistPolicy的实现原理、匹配算法、CIDR支持、IPv6处理与缓存优化展开。同时给出配置参数说明、规则定义方法、通配符支持与优先级处理机制，并提供实际使用场景、监控指标、日志记录与调试技巧，帮助开发者安全地保护敏感接口免受未授权访问。

## 项目结构
与安全策略相关的代码主要位于security包下，包括策略接口、具体策略实现、策略评估器、过滤器与认证管理器；配置与缓存相关在config包；数据库迁移脚本在resources/db/migration下。

```mermaid
graph TB
subgraph "安全策略"
SP["SecurityPolicy 接口"]
IWP["IpWhitelistPolicy 实现"]
RLP["RedisRateLimitPolicy 实现"]
TAP["ToolAccessPolicy 组合策略"]
EVAL["ReactiveSecurityPolicyEvaluator 评估器"]
CTX["PolicyEvaluationContext 上下文"]
RES["PolicyResult 结果"]
end
subgraph "请求链路"
FILTER["ApiKeyAuthWebFilter 过滤器"]
AUTH["ApiKeyReactiveAuthenticationManager 认证管理器"]
end
subgraph "配置与存储"
SEC_CFG["SecurityConfig 安全配置"]
CACHE_CFG["CacheConfig 缓存配置"]
APP_YML["application.yml 应用配置"]
DB_V1["V1__init_schema.sql 数据模型"]
DB_V2["V2__seed_data.sql 初始数据"]
end
SP --> IWP
SP --> RLP
TAP --> SP
EVAL --> SP
EVAL --> CTX
EVAL --> RES
FILTER --> AUTH
AUTH --> EVAL
SEC_CFG --> EVAL
SEC_CFG --> FILTER
CACHE_CFG --> EVAL
APP_YML --> SEC_CFG
DB_V1 --> TAP
DB_V2 --> TAP
```

图表来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)

## 核心组件
- SecurityPolicy：策略统一抽象，定义策略评估入口与返回结果类型。
- IpWhitelistPolicy：IP白名单策略的具体实现，负责从上下文提取客户端IP并依据规则进行匹配判定。
- ToolAccessPolicy：工具级访问控制组合策略，可聚合多个SecurityPolicy（如IP白名单、限流等）进行综合决策。
- ReactiveSecurityPolicyEvaluator：响应式策略评估器，按顺序或短路逻辑执行策略集合，生成最终PolicyResult。
- PolicyEvaluationContext：策略评估上下文，封装请求元信息（如来源IP、工具标识、租户信息等）。
- PolicyResult：策略评估结果，包含是否允许、拒绝原因、命中策略等信息。
- ApiKeyAuthWebFilter：网关过滤器，将请求接入认证与策略评估流程。
- ApiKeyReactiveAuthenticationManager：认证管理器，协调策略评估与鉴权结果。
- SecurityConfig：安全配置类，注册策略、过滤器与评估器。
- CacheConfig：缓存配置，为策略评估提供本地或分布式缓存能力（可选）。

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)

## 架构总览
下图展示一次请求从进入网关到完成IP白名单策略评估的关键路径。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant AuthMgr as "ApiKeyReactiveAuthenticationManager"
participant Evaluator as "ReactiveSecurityPolicyEvaluator"
participant Ctx as "PolicyEvaluationContext"
participant Policy as "IpWhitelistPolicy"
participant Result as "PolicyResult"
Client->>Filter : "HTTP 请求"
Filter->>AuthMgr : "触发认证与策略评估"
AuthMgr->>Ctx : "构建评估上下文(含来源IP)"
AuthMgr->>Evaluator : "执行策略集合"
Evaluator->>Policy : "调用IP白名单策略"
Policy-->>Evaluator : "返回匹配结果"
Evaluator-->>AuthMgr : "合并策略结果"
AuthMgr-->>Filter : "返回鉴权结果"
Filter-->>Client : "放行或拒绝响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 详细组件分析

### IpWhitelistPolicy 实现原理
- 职责定位
  - 作为SecurityPolicy的具体实现，负责基于客户端来源IP进行白名单匹配。
  - 与ToolAccessPolicy配合，参与工具级访问控制的综合决策。
- 输入与输出
  - 输入：PolicyEvaluationContext，包含请求来源IP、工具标识、租户信息等。
  - 输出：PolicyResult，包含是否允许、拒绝原因、命中策略名称等。
- 匹配流程
  - 从上下文中解析客户端IP。
  - 加载当前策略配置的白名单规则集合。
  - 对每条规则进行匹配判断，支持精确IP、CIDR段与通配符模式。
  - 若任一规则匹配成功则放行；否则拒绝。
- 关键特性
  - CIDR支持：对IPv4/IPv6网段进行掩码匹配。
  - IPv6处理：正确解析与比较IPv6地址，避免字符串误判。
  - 通配符支持：支持“*”前缀或后缀的模式匹配（例如“10.*”、“*.example.com”用于域名扩展场景）。
  - 优先级处理：规则可按优先级排序，高优先级先匹配；也可采用短路策略，首个命中即决定结果。
  - 缓存优化：对热点IP与规则匹配结果进行短期缓存，降低CPU与内存压力。

```mermaid
flowchart TD
Start(["进入策略"]) --> ExtractIP["从上下文提取客户端IP"]
ExtractIP --> LoadRules["加载白名单规则集"]
LoadRules --> SortRules{"是否需要按优先级排序?"}
SortRules --> |是| OrderRules["按优先级升序/降序排列"]
SortRules --> |否| Iterate["遍历规则"]
OrderRules --> Iterate
Iterate --> MatchType{"规则类型"}
MatchType --> |精确IP| ExactMatch["精确匹配"]
MatchType --> |CIDR段| CidrMatch["掩码匹配(IPv4/IPv6)"]
MatchType --> |通配符| WildcardMatch["模式匹配(*支持)"]
ExactMatch --> Decide{"匹配成功?"}
CidrMatch --> Decide
WildcardMatch --> Decide
Decide --> |是| Allow["返回允许结果"]
Decide --> |否| NextRule{"还有下一条规则?"}
NextRule --> |是| Iterate
NextRule --> |否| Deny["返回拒绝结果"]
Allow --> End(["结束"])
Deny --> End
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 策略评估与集成
- 评估器角色
  - ReactiveSecurityPolicyEvaluator负责串联多个SecurityPolicy实例，按顺序或短路逻辑执行，汇总PolicyResult。
- 组合策略
  - ToolAccessPolicy可将IP白名单与其他策略（如RedisRateLimitPolicy）组合，形成更全面的访问控制。
- 过滤器与认证
  - ApiKeyAuthWebFilter在请求进入时触发认证与策略评估；ApiKeyReactiveAuthenticationManager协调评估流程并返回鉴权结果。

```mermaid
classDiagram
class SecurityPolicy {
+evaluate(context) PolicyResult
}
class IpWhitelistPolicy {
+evaluate(context) PolicyResult
-extractIp(context) String
-matchRules(ip, rules) boolean
}
class RedisRateLimitPolicy {
+evaluate(context) PolicyResult
}
class ToolAccessPolicy {
+evaluate(context) PolicyResult
-policies : SecurityPolicy[]
}
class ReactiveSecurityPolicyEvaluator {
+evaluate(policies, context) PolicyResult
}
class PolicyEvaluationContext {
+getClientIp() String
+getToolId() String
}
class PolicyResult {
+isAllowed() boolean
+getReason() String
+getHitPolicy() String
}
SecurityPolicy <|.. IpWhitelistPolicy
SecurityPolicy <|.. RedisRateLimitPolicy
ToolAccessPolicy --> SecurityPolicy : "组合多个策略"
ReactiveSecurityPolicyEvaluator --> SecurityPolicy : "依次评估"
ReactiveSecurityPolicyEvaluator --> PolicyEvaluationContext : "读取上下文"
ReactiveSecurityPolicyEvaluator --> PolicyResult : "返回结果"
```

图表来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

### 配置参数与规则定义
- 配置位置
  - application.yml中可定义全局安全策略开关、默认白名单规则、缓存参数等。
  - 数据库表结构由V1__init_schema.sql定义，初始数据由V2__seed_data.sql提供，便于动态管理策略。
- 白名单规则字段建议
  - id：规则唯一标识
  - name：规则名称
  - type：规则类型（exact/cidr/wildcard）
  - value：规则值（IP/CIDR/模式）
  - priority：优先级（数值越小优先级越高）
  - enabled：是否启用
  - tool_id：关联工具（为空表示全局）
  - tenant_id：租户隔离（为空表示全局）
- 通配符支持
  - 支持“*”前缀或后缀，如“10.*”匹配10.0.0.0/8内任意主机，“*.example.com”可用于域名扩展场景。
- 优先级处理
  - 高优先级规则优先匹配；可配置短路策略，首个命中即决定结果。
- 示例场景
  - 仅允许特定网段访问敏感工具：添加CIDR规则“192.168.1.0/24”，priority=1，enabled=true。
  - 临时放开某IP：添加exact规则“203.0.113.5”，priority=0，enabled=true。
  - 通配符快速放行：添加wildcard规则“10.*”，priority=2，enabled=true。

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [V1__init_schema.sql](file://src/main/resources/db/migration/V1__init_schema.sql)
- [V2__seed_data.sql](file://src/main/resources/db/migration/V2__seed_data.sql)

### 使用案例与最佳实践
- 保护敏感接口
  - 为敏感工具配置严格的IP白名单，仅允许内部网段访问。
  - 结合ApiKey认证与IP白名单双重校验，提升安全性。
- 灰度发布与临时放行
  - 通过低优先级通配符规则快速放行测试IP，观察行为后再调整优先级或转为精确规则。
- 多租户隔离
  - 使用tenant_id区分不同租户的白名单规则，避免跨租户越权访问。
- 监控与告警
  - 收集被拒绝的请求数量与来源IP分布，设置阈值告警，及时发现异常扫描或攻击。

[本节为概念性内容，不直接分析具体文件]

## 依赖关系分析
- 组件耦合
  - IpWhitelistPolicy依赖PolicyEvaluationContext获取客户端IP，依赖PolicyResult返回评估结果。
  - ToolAccessPolicy聚合多个SecurityPolicy，增强组合灵活性。
  - ReactiveSecurityPolicyEvaluator统一管理策略执行顺序与短路逻辑。
- 外部依赖
  - 缓存配置（CacheConfig）可为策略评估提供短期缓存，减少重复计算。
  - 数据库迁移脚本（V1/V2）提供持久化策略数据的结构与初始样例。

```mermaid
graph LR
IWP["IpWhitelistPolicy"] --> CTX["PolicyEvaluationContext"]
IWP --> RES["PolicyResult"]
TAP["ToolAccessPolicy"] --> IWP
TAP --> RLP["RedisRateLimitPolicy"]
EVAL["ReactiveSecurityPolicyEvaluator"] --> TAP
EVAL --> CTX
EVAL --> RES
SEC_CFG["SecurityConfig"] --> EVAL
CACHE_CFG["CacheConfig"] --> EVAL
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ToolAccessPolicy.java](file://src/main/java/com/mcpgateway/security/policy/ToolAccessPolicy.java)
- [RedisRateLimitPolicy.java](file://src/main/java/com/mcpgateway/security/policy/RedisRateLimitPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [CacheConfig.java](file://src/main/java/com/mcpgateway/config/CacheConfig.java)

## 性能考量
- CPU与内存占用
  - 精确匹配与通配符匹配为O(n)复杂度（n为规则数），可通过缓存热点IP与规则命中结果降低开销。
  - CIDR匹配涉及位运算，IPv6比IPv4复杂度高，建议对热点网段单独缓存。
- 并发安全
  - 策略评估为无状态函数式调用，结合响应式框架天然具备并发友好特性。
  - 缓存层需保证线程安全与一致性，必要时引入分布式缓存以支持多实例共享。
- 缓存优化策略
  - 短期TTL缓存：针对高频IP与规则组合，设置较短过期时间，平衡一致性与性能。
  - 预编译规则：启动时加载并预处理规则索引（如按网段分桶），加速匹配过程。
- 评估顺序与短路
  - 合理排序规则，使常见命中靠前，尽早短路，减少后续规则评估成本。

[本节为通用性能指导，不直接分析具体文件]

## 故障排查指南
- 常见问题
  - 来源IP解析错误：检查代理链头（如X-Forwarded-For）是否正确传递真实客户端IP。
  - IPv6格式问题：确保规则中的IPv6地址为标准格式，避免压缩形式导致的匹配失败。
  - 规则优先级冲突：确认优先级数值与期望一致，必要时增加日志输出命中详情。
- 日志与指标
  - 记录每次策略评估的输入上下文、命中规则、结果与耗时。
  - 暴露拒绝次数、命中率、平均耗时等指标，便于监控与告警。
- 调试技巧
  - 开启策略评估的详细日志，打印规则列表与匹配过程。
  - 使用最小化规则集复现问题，逐步扩大范围定位根因。

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 结论
IpWhitelistPolicy通过灵活的规则定义、高效的匹配算法与合理的缓存策略，为MCP Gateway提供了可靠的IP白名单访问控制能力。结合组合策略与响应式评估器，可在保障安全性的同时维持高性能与可扩展性。建议在生产环境中完善监控与日志，持续优化规则与缓存策略，确保系统稳定与安全。

[本节为总结性内容，不直接分析具体文件]

## 附录
- 术语解释
  - CIDR：无类别域间路由，用于表示IP网段。
  - 通配符：使用“*”表示任意字符序列，简化规则表达。
  - 短路策略：一旦某个条件满足即停止后续评估，提高性能。
- 参考文件
  - 策略接口与实现：SecurityPolicy、IpWhitelistPolicy、RedisRateLimitPolicy
  - 评估与上下文：ReactiveSecurityPolicyEvaluator、PolicyEvaluationContext、PolicyResult
  - 过滤器与认证：ApiKeyAuthWebFilter、ApiKeyReactiveAuthenticationManager
  - 配置与数据：SecurityConfig、CacheConfig、application.yml、V1__init_schema.sql、V2__seed_data.sql

[本节为补充信息，不直接分析具体文件]