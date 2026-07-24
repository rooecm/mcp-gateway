# IP白名单策略

<cite>
**本文引用的文件**   
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [SecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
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
8. [故障排除指南](#故障排除指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本文件围绕IP白名单策略的实现与使用进行系统化说明，涵盖以下方面：
- 实现原理：IP地址匹配算法、CIDR支持、IPv6支持等特性
- 配置方式：规则添加、删除与批量配置方法
- IP提取逻辑：从请求头获取真实IP（如X-Forwarded-For、X-Real-IP）
- 配置示例与测试用例
- 性能优化：缓存机制与索引优化
- 常见问题排查与故障排除

## 项目结构
本项目采用分层与按功能域组织的方式。与安全策略相关的代码集中在 security 包下，其中IP白名单策略位于 policy 子包中；策略评估由安全过滤器触发，并通过策略评估器统一执行。

```mermaid
graph TB
subgraph "安全策略"
A["IpWhitelistPolicy<br/>IP白名单策略"]
B["ReactiveSecurityPolicyEvaluator<br/>策略评估器"]
C["PolicyEvaluationContext<br/>评估上下文"]
D["PolicyResult<br/>评估结果"]
end
subgraph "网关过滤链"
E["ApiKeyAuthWebFilter<br/>鉴权过滤器"]
F["SecurityConfig<br/>安全配置"]
end
subgraph "应用配置"
G["application.yml<br/>全局配置"]
end
E --> B
B --> A
B --> C
B --> D
F --> E
G --> F
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [application.yml](file://src/main/resources/application.yml)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [application.yml](file://src/main/resources/application.yml)

## 核心组件
- IpWhitelistPolicy：定义并实现IP白名单策略的核心逻辑，包括规则解析、匹配与结果判定
- ReactiveSecurityPolicyEvaluator：统一的策略评估入口，负责调度具体策略执行并聚合结果
- PolicyEvaluationContext：承载一次策略评估所需的上下文信息（如请求、客户端IP、策略参数等）
- PolicyResult：封装策略评估结果（允许/拒绝、原因、附加信息等）
- ApiKeyAuthWebFilter：在网关过滤链中触发策略评估，将上下文注入并处理评估结果
- SecurityConfig：注册过滤器与策略评估器，完成安全链装配
- application.yml：提供策略相关的全局或默认配置项

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)
- [application.yml](file://src/main/resources/application.yml)

## 架构总览
下图展示了从HTTP请求进入网关到IP白名单策略评估的完整流程。

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Filter as "ApiKeyAuthWebFilter"
participant Evaluator as "ReactiveSecurityPolicyEvaluator"
participant Context as "PolicyEvaluationContext"
participant Policy as "IpWhitelistPolicy"
participant Result as "PolicyResult"
Client->>Filter : "发起请求"
Filter->>Context : "构建评估上下文(含请求头、目标IP)"
Filter->>Evaluator : "执行策略评估"
Evaluator->>Policy : "调用IP白名单策略"
Policy-->>Evaluator : "返回匹配结果"
Evaluator-->>Filter : "返回评估结果"
Filter-->>Client : "放行或拒绝响应"
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

## 详细组件分析

### IP白名单策略（IpWhitelistPolicy）
- 职责
  - 维护白名单规则集合（支持单IP与CIDR段）
  - 解析并标准化IP地址（IPv4/IPv6）
  - 执行匹配算法，判断请求源IP是否在白名单内
  - 输出结构化评估结果（允许/拒绝及原因）

- 关键能力
  - CIDR支持：对形如“a.b.c.d/n”的规则进行前缀匹配
  - IPv6支持：对IPv6地址与CIDR进行规范化与匹配
  - 匹配算法：基于网络前缀长度与位运算的高效匹配
  - 错误处理：非法IP/CIDR格式校验与异常提示

- 数据结构与复杂度
  - 规则存储：建议使用有序集合或分段索引以加速匹配
  - 单次匹配时间复杂度：O(k)，k为规则数量；通过索引可降至近似O(1)~O(log k)

- 接口契约
  - 输入：PolicyEvaluationContext（包含客户端IP、策略参数等）
  - 输出：PolicyResult（包含是否允许、拒绝原因、诊断信息）

```mermaid
classDiagram
class IpWhitelistPolicy {
+evaluate(context) PolicyResult
-parseRules(rules) Rule[]
-normalizeIp(ip) IpAddress
-matchInCidr(ip, cidr) boolean
}
class PolicyEvaluationContext {
+getClientIp() String
+getHeaders() Map~String,String~
+getStrategyParams() Map~String,String~
}
class PolicyResult {
+isAllowed() boolean
+getReason() String
+getDetails() Map~String,Object~
}
IpWhitelistPolicy --> PolicyEvaluationContext : "读取上下文"
IpWhitelistPolicy --> PolicyResult : "返回结果"
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 策略评估器（ReactiveSecurityPolicyEvaluator）
- 职责
  - 统一编排多个安全策略的执行顺序与短路逻辑
  - 将上下文传递给各策略，汇总最终决策
  - 记录评估日志与指标，便于审计与排障

- 行为要点
  - 若任一策略拒绝，则立即返回拒绝结果（短路）
  - 所有策略均允许时，返回允许结果
  - 支持扩展新策略而无需修改现有调用方

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)

### 评估上下文（PolicyEvaluationContext）
- 职责
  - 封装一次策略评估所需的全部信息
  - 提供访问请求头、客户端IP、策略参数的便捷方法
  - 保证线程安全与不可变性（推荐）

章节来源
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)

### 评估结果（PolicyResult）
- 职责
  - 表达策略决策（允许/拒绝）
  - 携带拒绝原因与诊断细节，便于前端展示与日志追踪

章节来源
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 鉴权过滤器（ApiKeyAuthWebFilter）
- 职责
  - 在网关过滤链中拦截请求
  - 构建PolicyEvaluationContext并调用策略评估器
  - 根据评估结果决定是否放行或返回错误响应

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

### 安全配置（SecurityConfig）
- 职责
  - 注册ApiKeyAuthWebFilter到过滤链
  - 装配策略评估器与具体策略实例
  - 加载应用配置中的策略相关参数

章节来源
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)

### 应用配置（application.yml）
- 作用
  - 提供IP白名单策略的默认配置项（例如是否启用、默认规则、日志级别等）
  - 与其他安全策略共享的配置项（如超时、重试、限流等）

章节来源
- [application.yml](file://src/main/resources/application.yml)

## 依赖关系分析
- 组件耦合
  - ApiKeyAuthWebFilter 依赖 ReactiveSecurityPolicyEvaluator
  - ReactiveSecurityPolicyEvaluator 依赖 IpWhitelistPolicy、PolicyEvaluationContext、PolicyResult
  - IpWhitelistPolicy 依赖 PolicyEvaluationContext 与 PolicyResult
- 外部依赖
  - 网络库用于IP/CIDR解析与匹配（Java标准库或第三方库）
  - 可选：缓存层（本地或分布式）以提升规则命中性能

```mermaid
graph LR
Filter["ApiKeyAuthWebFilter"] --> Evaluator["ReactiveSecurityPolicyEvaluator"]
Evaluator --> Context["PolicyEvaluationContext"]
Evaluator --> Result["PolicyResult"]
Evaluator --> Policy["IpWhitelistPolicy"]
```

图表来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

章节来源
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)

## 性能考虑
- 规则索引
  - 将规则按网段分组或使用Trie/分段索引，减少全量扫描
  - 针对高频访问的网段建立热点缓存
- 缓存机制
  - 策略评估结果短期缓存（按客户端IP+策略键），降低重复计算
  - 规则变更时失效对应缓存条目
- 匹配算法
  - 优先使用位运算与预计算的掩码表，提升CIDR匹配速度
  - 对IPv6地址进行规范化，避免重复解析
- 并发与内存
  - 规则集合与缓存结构需线程安全
  - 控制缓存大小与过期策略，防止内存膨胀

[本节为通用性能建议，不直接分析具体文件]

## 故障排除指南
- 常见现象
  - 合法IP被拒绝：检查IP提取逻辑是否正确，确认代理转发头优先级
  - 大量误判：核对CIDR格式与掩码长度，验证IPv6地址规范
  - 性能抖动：检查规则数量与缓存命中率，必要时扩容或优化索引
- 排查步骤
  - 查看策略评估日志，定位拒绝原因与匹配过程
  - 打印PolicyEvaluationContext的关键字段（客户端IP、请求头）
  - 校验application.yml中的策略开关与默认规则
- 快速修复
  - 修正错误的CIDR表示（如无效掩码）
  - 调整代理转发头的信任列表，确保X-Forwarded-For/X-Real-IP可信
  - 增加热点网段的缓存或索引

章节来源
- [ReactiveSecurityPolicyEvaluator.java](file://src/main/java/com/mcpgateway/security/policy/ReactiveSecurityPolicyEvaluator.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [application.yml](file://src/main/resources/application.yml)

## 结论
IP白名单策略通过清晰的组件划分与可扩展的评估框架，实现了高可用、高性能的访问控制。结合CIDR与IPv6支持、完善的IP提取逻辑以及缓存与索引优化，可在复杂网络环境中稳定运行。建议在上线前充分进行边界用例与压力测试，并建立完善的监控与告警体系。

[本节为总结性内容，不直接分析具体文件]

## 附录

### 配置方式与示例
- 规则管理
  - 添加规则：新增单IP或CIDR条目，提交后刷新策略缓存
  - 删除规则：移除指定条目，同步更新缓存
  - 批量配置：通过配置文件或管理接口一次性导入多条规则
- 配置项参考
  - 启用开关：是否启用IP白名单策略
  - 默认规则：服务启动时的初始白名单
  - 日志级别：策略评估的详细程度
  - 缓存策略：缓存键、过期时间与最大容量

章节来源
- [application.yml](file://src/main/resources/application.yml)
- [SecurityConfig.java](file://src/main/java/com/mcpgateway/config/SecurityConfig.java)

### IP地址提取逻辑
- 提取顺序（建议）
  - X-Forwarded-For：取最左侧非空且合法的IP
  - X-Real-IP：作为备选
  - 连接远端地址：当上述头部缺失或不合法时使用
- 注意事项
  - 仅信任受控代理设置的头部，避免伪造
  - 对多值与空格分隔进行清洗与校验
  - 对IPv6地址进行规范化处理

章节来源
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
- [ApiKeyAuthWebFilter.java](file://src/main/java/com/mcpgateway/security/filter/ApiKeyAuthWebFilter.java)

### 测试用例设计
- 正向用例
  - 单IP在白名单内：应允许
  - CIDR段覆盖请求IP：应允许
  - IPv6地址在白名单内：应允许
- 反向用例
  - 单IP不在白名单内：应拒绝
  - CIDR段不覆盖请求IP：应拒绝
  - 非法IP/CIDR格式：应拒绝并给出明确原因
- 边界用例
  - /32与/0的特殊掩码
  - IPv4映射的IPv6地址
  - 超大规则集下的性能回归测试

章节来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyResult.java](file://src/main/java/com/mcpgateway/security/policy/PolicyResult.java)

### 匹配算法流程图
```mermaid
flowchart TD
Start(["开始"]) --> Parse["解析请求头与连接地址<br/>提取候选IP"]
Parse --> Validate{"IP格式有效?"}
Validate --> |否| Reject["拒绝并记录原因"]
Validate --> |是| Normalize["规范化IP(IPv4/IPv6)"]
Normalize --> LoadRules["加载白名单规则(含CIDR)"]
LoadRules --> Match{"是否存在匹配的CIDR或单IP?"}
Match --> |是| Allow["允许"]
Match --> |否| Reject
Allow --> End(["结束"])
Reject --> End
```

图表来源
- [IpWhitelistPolicy.java](file://src/main/java/com/mcpgateway/security/policy/IpWhitelistPolicy.java)
- [PolicyEvaluationContext.java](file://src/main/java/com/mcpgateway/security/policy/PolicyEvaluationContext.java)
