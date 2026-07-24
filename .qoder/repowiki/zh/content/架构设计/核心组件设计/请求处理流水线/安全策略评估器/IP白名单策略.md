# IP白名单策略

<cite>
**本文引用的文件**   
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [SecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [application.yml](file://src/main/resources/application.yml)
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
本文件围绕IP白名单策略的实现与使用进行系统化说明，覆盖实现原理、配置方法、支持的地址格式与匹配规则、验证算法与性能优化、动态更新与缓存策略、常见使用场景，以及扩展方案（如IP解析、地理位置查询、黑名单集成）和监控指标。文档面向不同技术背景的读者，力求以循序渐进的方式呈现从概念到落地的完整路径。

## 项目结构
本项目采用分层与按功能域组织相结合的结构。与安全策略相关的代码集中在 security 包下，其中：
- policy 子包包含策略接口、评估器与各具体策略实现；
- filter 子包提供请求过滤入口；
- manager 子包负责认证流程编排；
- resources 下的应用配置文件用于加载策略开关与参数。

```mermaid
graph TB
subgraph "安全层"
F["ApiKeyAuthWebFilter<br/>请求过滤入口"]
M["ApiKeyReactiveAuthenticationManager<br/>认证管理器"]
E["ReactiveSecurityPolicyEvaluator<br/>策略评估器"]
P_IP["IpWhitelistPolicy<br/>IP白名单策略"]
Ctx["PolicyEvaluationContext<br/>评估上下文"]
Res["PolicyResult<br/>评估结果"]
end
F --> M
M --> E
E --> P_IP
E --> Ctx
E --> Res
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 核心组件
- 策略接口与结果
  - SecurityPolicy：定义策略的统一评估接口，便于扩展新的访问控制策略。
  - PolicyResult：封装策略评估的判定结果与附加信息，供上层统一处理。
- 策略评估器
  - ReactiveSecurityPolicyEvaluator：在响应式链路中依次执行各策略，聚合结果并短路失败。
- 评估上下文
  - PolicyEvaluationContext：承载一次评估所需的输入数据，包括客户端IP、会话元数据、策略配置等。
- IP白名单策略
  - IpWhitelistPolicy：基于配置的允许IP集合进行匹配判断，支持多种地址格式与网段表达。
- 过滤器与认证管理器
  - ApiKeyAuthWebFilter：拦截请求，提取上下文并触发认证与策略评估。
  - ApiKeyReactiveAuthenticationManager：协调认证与策略评估，将结果注入安全上下文。

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

## 架构总览
下图展示了单次请求在网关中的安全评估流程，重点体现IP白名单策略在整体评估链中的位置与交互方式。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Manager as "ApiKeyReactiveAuthenticationManager"
participant Evaluator as "ReactiveSecurityPolicyEvaluator"
participant WL as "IpWhitelistPolicy"
participant Ctx as "PolicyEvaluationContext"
participant Result as "PolicyResult"
Client->>Filter : "发起HTTP请求"
Filter->>Manager : "触发认证与策略评估"
Manager->>Ctx : "构建评估上下文(含客户端IP)"
Manager->>Evaluator : "执行策略评估"
Evaluator->>WL : "调用IP白名单策略"
WL->>Ctx : "读取IP与策略配置"
WL-->>Evaluator : "返回匹配结果"
Evaluator->>Result : "汇总策略结果"
Evaluator-->>Manager : "返回最终评估结果"
Manager-->>Filter : "完成认证/授权决策"
Filter-->>Client : "放行或拒绝"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 详细组件分析

### IP白名单策略（IpWhitelistPolicy）
- 职责
  - 根据当前请求的客户端IP与已配置的允许列表进行匹配判定。
  - 支持IPv4、IPv6与CIDR网段表达式，提供精确匹配与范围匹配能力。
- 关键行为
  - 解析与归一化：对IPv4/IPv6字符串进行规范化处理，避免大小写与压缩形式差异导致误判。
  - CIDR匹配：将目标IP与网段前缀长度进行位运算比较，快速判定是否属于某网段。
  - 短路逻辑：一旦命中允许列表即放行；若未命中且存在“仅允许”模式则拒绝。
  - 空集与默认策略：当白名单为空时，可配置为“全部拒绝”或“全部允许”的策略语义。
- 数据结构与复杂度
  - 允许列表通常以集合存储，CIDR项预计算网络掩码与起始/结束区间，使匹配达到O(1)或O(logN)。
  - IPv4/IPv6解析为数值型表示后，比较操作常数时间完成。
- 错误处理
  - 非法IP/CIDR格式应记录告警并忽略该条目，避免影响整体可用性。
  - 配置加载失败时回退到默认策略，确保系统稳定。
- 性能优化
  - 预编译与缓存：启动时预解析所有CIDR项，运行时直接命中内存结构。
  - 批量匹配：优先进行精确匹配，再尝试网段匹配，减少不必要的计算。
  - 线程安全：只读结构在并发环境下无需加锁，提升吞吐。

```mermaid
flowchart TD
Start(["进入策略"]) --> ReadCfg["读取白名单配置"]
ReadCfg --> ParseIP["解析客户端IP"]
ParseIP --> Valid{"IP格式有效?"}
Valid --> |否| Reject["拒绝并记录告警"]
Valid --> |是| ExactMatch["精确匹配IPv4/IPv6"]
ExactMatch --> HitExact{"命中?"}
HitExact --> |是| Allow["放行"]
HitExact --> |否| CidrCheck["遍历CIDR网段"]
CidrCheck --> InRange{"落入网段?"}
InRange --> |是| Allow
InRange --> |否| Next["继续下一个网段"]
Next --> More{"还有网段?"}
More --> |是| CidrCheck
More --> |否| Default["应用默认策略(全拒/全放)"]
Default --> End(["结束"])
Allow --> End
Reject --> End
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

### 策略评估器（ReactiveSecurityPolicyEvaluator）
- 职责
  - 在响应式流中顺序执行多个策略，任一策略拒绝则短路返回。
  - 聚合各策略的结果，形成统一的评估结果对象。
- 关键行为
  - 策略注册与排序：支持按优先级执行，保证关键策略先于通用策略运行。
  - 上下文传递：将PolicyEvaluationContext在各策略间共享，避免重复解析。
  - 结果合并：将各策略的判定与原因信息汇总，便于审计与排障。
- 性能考量
  - 短路机制减少无效计算。
  - 异步非阻塞执行，适配高并发场景。

```mermaid
classDiagram
class ReactiveSecurityPolicyEvaluator {
+evaluate(context) PolicyResult
+register(policy, priority) void
-applyPolicies(context) PolicyResult
}
class SecurityPolicy {
<<interface>>
+evaluate(context) PolicyResult
}
class IpWhitelistPolicy {
+evaluate(context) PolicyResult
}
class PolicyEvaluationContext {
+getClientIp() String
+getStrategyConfig() Map
}
class PolicyResult {
+isAllowed() boolean
+getReason() String
}
ReactiveSecurityPolicyEvaluator --> SecurityPolicy : "执行"
SecurityPolicy <|.. IpWhitelistPolicy : "实现"
ReactiveSecurityPolicyEvaluator --> PolicyEvaluationContext : "读取"
ReactiveSecurityPolicyEvaluator --> PolicyResult : "产出"
```

图表来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 过滤器与认证管理器（ApiKeyAuthWebFilter / ApiKeyReactiveAuthenticationManager）
- 职责
  - 过滤器负责从请求中提取必要信息（如客户端IP），构造评估上下文并委托认证管理器。
  - 认证管理器协调认证与策略评估，将结果写入安全上下文，决定是否放行。
- 关键行为
  - 上下文构建：从请求头、代理转发头或连接信息中获取真实客户端IP。
  - 策略联动：在认证通过后执行策略评估，确保访问控制生效。
  - 异常处理：对非法请求或策略拒绝进行统一响应。

```mermaid
sequenceDiagram
participant Filter as "ApiKeyAuthWebFilter"
participant Manager as "ApiKeyReactiveAuthenticationManager"
participant Ctx as "PolicyEvaluationContext"
participant Eval as "ReactiveSecurityPolicyEvaluator"
Filter->>Manager : "触发认证"
Manager->>Ctx : "构建上下文(含IP)"
Manager->>Eval : "执行策略评估"
Eval-->>Manager : "返回评估结果"
Manager-->>Filter : "完成决策"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)

## 依赖关系分析
- 内部依赖
  - 过滤器依赖认证管理器，认证管理器依赖策略评估器，评估器依赖具体策略实现。
  - 策略实现依赖评估上下文与结果对象，保持低耦合与高内聚。
- 外部依赖
  - 配置加载来自应用配置文件，支持热更新时需结合配置中心或监听机制。
  - 可选地依赖Redis或本地缓存以提升动态更新与命中率。

```mermaid
graph LR
A["ApiKeyAuthWebFilter"] --> B["ApiKeyReactiveAuthenticationManager"]
B --> C["ReactiveSecurityPolicyEvaluator"]
C --> D["IpWhitelistPolicy"]
C --> E["PolicyEvaluationContext"]
C --> F["PolicyResult"]
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 性能考量
- 解析与匹配
  - 将IPv4/IPv6解析为数值类型，配合CIDR前缀掩码进行位运算，降低CPU开销。
  - 预编译CIDR项，避免运行时重复计算。
- 缓存策略
  - 建议对策略配置与解析结果进行内存缓存，设置合理的过期时间与失效通知。
  - 在集群环境中可使用分布式缓存（如Redis）同步策略变更。
- 评估顺序与短路
  - 将高频命中且计算简单的策略前置，尽早短路以减少后续成本。
- 资源与并发
  - 策略实现应为无状态与线程安全，避免锁竞争。
  - 在高并发下关注GC压力，尽量复用对象与避免频繁分配。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见问题
  - 客户端IP不正确：检查反向代理配置与请求头（如X-Forwarded-For、X-Real-IP）是否正确传递。
  - CIDR格式错误：确认配置项符合标准语法，非法条目将被忽略并记录告警。
  - 策略未生效：确认策略已注册且优先级正确，评估器是否被调用。
- 日志与指标
  - 建议在策略评估处输出关键日志（如IP、匹配结果、耗时）。
  - 暴露策略命中/拒绝计数与延迟指标，便于监控与告警。
- 回滚与降级
  - 配置加载失败时应回退到默认策略，保障服务可用。
  - 提供临时关闭白名单的能力键，用于紧急恢复。

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [application.yml](file://src/main/resources/application.yml)

## 结论
IP白名单策略通过清晰的组件划分与响应式评估链路，实现了高性能、可扩展的访问控制能力。借助预编译与缓存优化，可在高并发场景下保持稳定表现。结合监控与日志，可有效支撑运维排障与持续优化。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 支持的IP地址格式与匹配规则
- IPv4：点分十进制格式，例如“192.168.1.1”。
- IPv6：十六进制冒号分隔格式，支持压缩写法，例如“::1”、“2001:db8::1”。
- CIDR网段：IP/前缀长度，例如“10.0.0.0/24”、“2001:db8::/48”。
- 匹配规则
  - 精确匹配优先，随后进行CIDR范围匹配。
  - 支持“仅允许”与“允许+例外”两种语义，可通过配置切换。
  - 非法条目会被忽略并记录告警，不影响其他条目生效。

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

### 配置方法与示例
- 配置项建议
  - 白名单开关：启用/禁用IP白名单策略。
  - 允许列表：包含IPv4、IPv6与CIDR条目。
  - 默认策略：当白名单为空时的全局行为（全拒/全放）。
  - 代理信任头：指定可信的客户端IP来源头。
- 示例（示意）
  - 启用白名单并配置若干IPv4与CIDR条目。
  - 配置IPv6地址与网段。
  - 设置默认策略为“全拒”，仅在明确允许的范围内放行。

章节来源
- [application.yml](file://src/main/resources/application.yml)

### 动态更新机制与缓存策略
- 动态更新
  - 通过配置中心或管理接口推送新策略，触发内存缓存刷新。
  - 支持灰度发布与回滚，确保平滑过渡。
- 缓存策略
  - 本地内存缓存：短TTL与失效通知，减少跨节点传播延迟。
  - 分布式缓存：在集群环境保持一致性，注意读写一致性与一致性哈希。
- 一致性保障
  - 版本号与校验和，防止脏数据污染。
  - 原子替换策略表，避免部分更新导致的中间态。

[本节为通用指导，不直接分析具体文件]

### 常见使用场景
- 数据中心内网访问：仅允许特定网段访问敏感工具或服务。
- 合作伙伴接入：限定合作方出口IP或网段，增强安全性。
- 多租户隔离：按租户维度维护独立白名单，实现细粒度控制。
- 应急管控：在异常情况下临时收紧或放宽白名单，快速响应风险。

[本节为通用指导，不直接分析具体文件]

### 扩展方案
- IP地址解析
  - 支持从多级代理头解析真实IP，考虑可信代理链与跳数限制。
  - 提供解析失败的回退策略与告警。
- 地理位置查询
  - 在策略评估前或异步阶段进行GeoIP查询，结合地区白名单策略。
  - 引入本地Geo数据库或远程服务，注意超时与降级。
- 黑名单集成
  - 与现有黑名单库对接，实现“白名单优先、黑名单兜底”的组合策略。
  - 黑名单增量更新与热点IP快速命中。

[本节为通用指导，不直接分析具体文件]

### 策略评估的性能指标与监控方法
- 指标建议
  - 评估耗时：P50/P95/P99延迟。
  - 命中率与拒绝率：按策略维度统计。
  - 配置变更频率与版本：跟踪策略演进。
  - 解析失败次数：定位配置问题。
- 监控与告警
  - 暴露Prometheus指标端点，采集上述指标。
  - 设置阈值告警，如拒绝率突增、延迟飙升。
  - 结合日志追踪，关联请求ID与策略评估详情。

[本节为通用指导，不直接分析具体文件]