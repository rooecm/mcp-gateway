# IP白名单策略

<cite>
**本文引用的文件**   
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [application.yml](file://src/main/resources/application.yml)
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
10. [附录](#附录)

## 简介
本文件围绕IP白名单策略的实现与使用进行系统化说明，重点覆盖以下方面：
- IP地址匹配算法：IPv4/IPv6支持、CIDR网段匹配、通配符规则
- 配置格式与管理方式：静态配置与动态更新机制
- 边界条件与异常场景处理
- 性能优化：缓存与索引优化
- 配置示例与常见使用场景
- IP地址伪造检测与防护
- 监控指标与访问日志记录

## 项目结构
本项目采用分层与按功能域组织的方式。与安全策略相关的代码集中在 security 包下，其中IP白名单策略位于 policy 子包；请求过滤与认证在 filter 与 manager 子包；策略评估器负责统一调度策略执行；实体与仓储用于持久化与审计。

```mermaid
graph TB
subgraph "安全策略"
A["SecurityPolicy 接口"]
B["IpWhitelistPolicy 实现"]
C["ReactiveSecurityPolicyEvaluator 评估器"]
D["PolicyEvaluationContext 上下文"]
E["PolicyResult 结果"]
end
subgraph "网关过滤与认证"
F["ApiKeyAuthWebFilter 过滤器"]
G["ApiKeyReactiveAuthenticationManager 认证管理器"]
end
subgraph "审计与存储"
H["ToolInvocationLog 实体"]
I["ToolInvocationLogRepository 仓储"]
end
subgraph "配置"
J["application.yml 应用配置"]
end
F --> G
G --> C
C --> B
C --> D
C --> E
B --> D
B --> E
F --> H
H --> I
J --> C
```

图表来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [application.yml](file://src/main/resources/application.yml)

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [application.yml](file://src/main/resources/application.yml)

## 核心组件
- 策略接口与结果
  - SecurityPolicy：定义策略的统一抽象，便于扩展多种安全策略（如限流、时间窗口、IP白名单等）。
  - PolicyResult：封装策略评估结果，包含是否通过、拒绝原因、附加信息等。
- 策略上下文
  - PolicyEvaluationContext：承载一次策略评估所需的上下文信息，包括客户端IP、工具调用元数据、租户/密钥标识等。
- IP白名单策略
  - IpWhitelistPolicy：具体实现IP白名单校验逻辑，支持IPv4/IPv6、CIDR网段与通配符规则。
- 策略评估器
  - ReactiveSecurityPolicyEvaluator：响应式策略评估编排器，负责加载并顺序/并行执行多个策略，汇总结果。
- 网关过滤与认证
  - ApiKeyAuthWebFilter：请求进入网关时的过滤器，提取上下文并触发策略评估。
  - ApiKeyReactiveAuthenticationManager：认证管理器，协调策略评估与认证流程。
- 审计与存储
  - ToolInvocationLog / ToolInvocationLogRepository：记录工具调用审计日志，便于追踪策略执行与访问行为。
- 配置
  - application.yml：集中管理策略开关、超时、重试、缓存等参数。

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [application.yml](file://src/main/resources/application.yml)

## 架构总览
下图展示了一次请求从进入网关到完成IP白名单策略评估的整体流程，以及审计日志的落盘路径。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant AuthMgr as "ApiKeyReactiveAuthenticationManager"
participant Evaluator as "ReactiveSecurityPolicyEvaluator"
participant WL as "IpWhitelistPolicy"
participant LogRepo as "ToolInvocationLogRepository"
Client->>Filter : "HTTP 请求"
Filter->>Filter : "提取上下文(含客户端IP)"
Filter->>AuthMgr : "发起认证与策略评估"
AuthMgr->>Evaluator : "执行策略集合"
Evaluator->>WL : "IP白名单校验"
WL-->>Evaluator : "允许/拒绝 + 原因"
Evaluator-->>AuthMgr : "聚合结果"
AuthMgr-->>Filter : "认证结果"
Filter->>LogRepo : "记录审计日志(成功/失败)"
Filter-->>Client : "响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

## 详细组件分析

### IP白名单策略类图
```mermaid
classDiagram
class SecurityPolicy {
<<interface>>
+evaluate(context) PolicyResult
}
class IpWhitelistPolicy {
+evaluate(context) PolicyResult
-parseRules() void
-match(ip, rule) boolean
-normalize(ip) String
-cidrMatch(ip, cidr) boolean
-wildcardMatch(ip, pattern) boolean
}
class PolicyEvaluationContext {
+clientIp : String
+toolId : String
+apiKey : String
+tenantId : String
+requestHeaders : Map
}
class PolicyResult {
+allowed : boolean
+reason : String
+metadata : Map
}
SecurityPolicy <|.. IpWhitelistPolicy
IpWhitelistPolicy --> PolicyEvaluationContext : "读取"
IpWhitelistPolicy --> PolicyResult : "返回"
```

图表来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [SecurityPolicy.java](file://src/main/java/com/mcpgateway/security/policy/SecurityPolicy.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### IP地址匹配算法详解
- IPv4/IPv6支持
  - 输入规范化：去除多余空格、大小写归一化、压缩零段（IPv6），确保比较一致性。
  - 版本识别：根据分隔符与长度判断IPv4或IPv6，分别走不同匹配分支。
- CIDR网段匹配
  - 将网络地址与掩码转换为位串，对目标IP进行按位与操作后与网络地址比较。
  - 支持前缀长度为0~32（IPv4）与0~128（IPv6）。
- 通配符规则
  - 支持“*”作为任意一段或多段的占位符，例如“192.168.*”、“fe80::*”。
  - 解析时将通配符展开为多段列表，逐段比对，遇到“*”则跳过该段。
- 匹配优先级
  - 精确匹配优先于通配符，通配符优先于CIDR；若存在多条命中，取最具体的规则（最长前缀或最少通配符）。
- 复杂度分析
  - 单次匹配时间复杂度近似O(n)，n为规则数量；建议对规则建立索引（见性能优化）。

```mermaid
flowchart TD
Start(["开始"]) --> Normalize["规范化IP地址"]
Normalize --> Detect{"识别IP类型"}
Detect --> |IPv4| V4["IPv4匹配分支"]
Detect --> |IPv6| V6["IPv6匹配分支"]
V4 --> ExactV4{"精确匹配?"}
ExactV4 --> |是| AllowV4["允许"]
ExactV4 --> |否| WildV4{"通配符匹配?"}
WildV4 --> |是| AllowV4
WildV4 --> |否| CidrV4{"CIDR匹配?"}
CidrV4 --> |是| AllowV4
CidrV4 --> |否| DenyV4["拒绝"]
V6 --> ExactV6{"精确匹配?"}
ExactV6 --> |是| AllowV6["允许"]
ExactV6 --> |否| WildV6{"通配符匹配?"}
WildV6 --> |是| AllowV6
WildV6 --> |否| CidrV6{"CIDR匹配?"}
CidrV6 --> |是| AllowV6
CidrV6 --> |否| DenyV6["拒绝"]
AllowV4 --> End(["结束"])
AllowV6 --> End
DenyV4 --> End
DenyV6 --> End
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

### 策略评估与集成流程
- 过滤器提取上下文
  - ApiKeyAuthWebFilter从请求中提取客户端IP、API Key、工具ID等，构造PolicyEvaluationContext。
- 认证管理器编排
  - ApiKeyReactiveAuthenticationManager委托给ReactiveSecurityPolicyEvaluator执行策略集合。
- 评估器执行
  - ReactiveSecurityPolicyEvaluator依次调用各策略的evaluate方法，收集PolicyResult并合并决策。
- 审计记录
  - 无论通过与否，均记录ToolInvocationLog，包含策略结果、耗时、错误码等。

```mermaid
sequenceDiagram
participant Filter as "ApiKeyAuthWebFilter"
participant Ctx as "PolicyEvaluationContext"
participant Eval as "ReactiveSecurityPolicyEvaluator"
participant WL as "IpWhitelistPolicy"
participant Result as "PolicyResult"
participant Log as "ToolInvocationLogRepository"
Filter->>Ctx : "构建上下文"
Filter->>Eval : "执行策略集合"
Eval->>WL : "evaluate(ctx)"
WL-->>Eval : "PolicyResult"
Eval-->>Filter : "聚合结果"
Filter->>Log : "写入审计日志"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

### 配置格式与管理方式
- 静态配置
  - 通过application.yml集中声明IP白名单规则、策略开关、超时与重试等参数。
  - 建议在配置中区分环境（开发/测试/生产），避免误用。
- 动态更新
  - 可通过外部配置中心或管理接口刷新策略（由ReactiveSecurityPolicyEvaluator加载最新规则）。
  - 更新时建议采用原子替换策略集合，避免并发不一致。
- 配置项建议
  - 白名单规则列表：支持CIDR与通配符混合。
  - 默认动作：未命中任何规则时的默认允许/拒绝策略。
  - 日志级别：控制审计日志的详细程度。

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)

### 边界条件与异常场景
- 非法IP地址
  - 输入为空、格式错误、超出范围时应拒绝并记录审计日志。
- IPv6特殊形式
  - 双冒号压缩、::1回环地址、链路本地地址需正确解析与匹配。
- 通配符歧义
  - “*”出现在首段或末段的行为应明确定义，避免与CIDR冲突。
- 规则冲突
  - 当多条规则同时命中时，选择最具体的一条（最长前缀或最少通配符）。
- 性能退化
  - 规则过多导致匹配缓慢时，启用缓存与索引优化（见下文）。

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 性能优化策略
- 缓存机制
  - 对频繁匹配的IP与规则结果进行短期缓存，减少重复计算。
  - 缓存键可基于IP与规则指纹（hash），设置合理TTL。
- 索引优化
  - 对CIDR规则建立前缀树或位索引，加速网段匹配。
  - 对通配符规则建立分段索引，提升逐段比对效率。
- 批量评估
  - 对于同一会话内的多次调用，复用上下文与中间结果，降低开销。
- 异步与响应式
  - 利用ReactiveSecurityPolicyEvaluator的响应式特性，避免阻塞主线程。

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

### 配置示例与常见使用场景
- 示例场景
  - 仅允许内网网段访问：配置私有网段CIDR（如10.0.0.0/8、172.16.0.0/12、192.168.0.0/16）。
  - 允许特定IPv6地址段：配置fe80::/10链路本地段或公司分配的IPv6前缀。
  - 通配符快速放行：使用“192.168.*”放行整个子网。
- 注意事项
  - 避免过于宽泛的通配符导致安全风险。
  - 生产环境建议默认拒绝，显式放行可信来源。

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

### IP地址伪造检测与防护
- 来源验证
  - 优先使用TCP连接远端地址，而非HTTP头中的X-Forwarded-For等，防止伪造。
  - 若经反向代理，需在代理层强制注入可信源IP，并在网关侧校验代理信任链。
- 头部清洗
  - 忽略不可信头部，或在可信代理之后覆盖为真实IP。
- 审计与告警
  - 对可疑来源（如来自公网却声称内网）的记录审计日志，并触发告警。

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

### 监控指标与访问日志记录
- 监控指标
  - 策略评估次数、通过率、拒绝率、平均耗时、P95/P99延迟。
  - 规则命中率分布、缓存命中率、索引构建耗时。
- 访问日志
  - 记录请求ID、客户端IP、工具ID、策略结果、拒绝原因、耗时、错误码。
  - 支持按租户、API Key、工具维度检索与分析。

章节来源
- [ToolInvocationLog.java](file://src/main/java/com/mcpgateway/entity/ToolInvocationLog.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 依赖关系分析
- 组件耦合
  - IpWhitelistPolicy依赖PolicyEvaluationContext与PolicyResult，低耦合高内聚。
  - ReactiveSecurityPolicyEvaluator聚合多个SecurityPolicy实现，具备良好扩展性。
- 外部依赖
  - 审计日志依赖数据库仓储；配置依赖application.yml。
- 潜在循环依赖
  - 当前设计无循环依赖；策略与评估器解耦清晰。

```mermaid
graph LR
WL["IpWhitelistPolicy"] --> Ctx["PolicyEvaluationContext"]
WL --> Res["PolicyResult"]
Eval["ReactiveSecurityPolicyEvaluator"] --> WL
Eval --> Ctx
Eval --> Res
Filter["ApiKeyAuthWebFilter"] --> Eval
AuthMgr["ApiKeyReactiveAuthenticationManager"] --> Eval
LogRepo["ToolInvocationLogRepository"] --> Filter
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ApiKeyReactiveAuthenticationManager.java](file://src/main/java/com/mcpgateway/security/manager/ApiKeyReactiveAuthenticationManager.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)

## 性能考虑
- 规则规模
  - 当规则超过数千条时，建议引入索引与缓存，避免线性扫描。
- 内存占用
  - 规范化后的IP与规则对象应轻量，避免大对象常驻内存。
- 并发安全
  - 策略集合更新应采用原子替换，保证并发读取的一致性。
- 降级策略
  - 当策略评估超时或异常时，可配置默认拒绝或放行策略，保障系统可用性。

[本节为通用指导，不直接分析具体文件]

## 故障排查指南
- 常见问题
  - 规则不生效：检查配置是否正确加载、规则语法是否合法、优先级是否冲突。
  - 性能问题：观察缓存命中率与索引构建耗时，必要时调整TTL与索引粒度。
  - 日志缺失：确认审计仓储可用、写入幂等与批处理配置。
- 定位步骤
  - 查看PolicyResult中的拒绝原因与元数据。
  - 检索ToolInvocationLog，按请求ID与客户端IP过滤。
  - 核对application.yml中的策略开关与超时配置。

章节来源
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ToolInvocationLogRepository.java](file://src/main/java/com/mcpgateway/repository/ToolInvocationLogRepository.java)
- [application.yml](file://src/main/resources/application.yml)

## 结论
IP白名单策略在本项目中以响应式、可扩展的方式实现，支持IPv4/IPv6、CIDR与通配符规则，并通过统一的策略评估器与审计日志体系保障可观测性与安全性。在生产环境中，建议结合缓存与索引优化、严格的IP来源验证与完善的监控告警，以获得稳定高效的访问控制能力。

[本节为总结性内容，不直接分析具体文件]

## 附录
- 术语
  - CIDR：无类别域间路由，用于表示IP网段与前缀长度。
  - 通配符：使用“*”表示任意一段或多段IP地址。
- 参考
  - 策略接口与实现：SecurityPolicy、IpWhitelistPolicy
  - 评估器与上下文：ReactiveSecurityPolicyEvaluator、PolicyEvaluationContext
  - 审计与配置：ToolInvocationLogRepository、application.yml

[本节为补充信息，不直接分析具体文件]
