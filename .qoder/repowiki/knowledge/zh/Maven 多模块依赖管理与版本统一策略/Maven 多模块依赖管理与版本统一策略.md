---
kind: dependency_management
name: Maven 多模块依赖管理与版本统一策略
category: dependency_management
scope:
    - '**'
source_files:
    - pom.xml
    - mcp-common/pom.xml
    - mcp-storage/pom.xml
    - mcp-security/pom.xml
    - mcp-registry/pom.xml
    - mcp-adapter/pom.xml
    - mcp-runtime/pom.xml
    - mcp-admin/pom.xml
    - mcp-gateway-app/pom.xml
---

## 1. 使用的系统与方案
- **构建工具**：Maven（pom 聚合工程）
- **父 POM 继承**：基于 `spring-boot-starter-parent:3.5.15`，统一 Java 21、编码与报告输出。
- **依赖集中管理**：根 `pom.xml` 的 `<dependencyManagement>` 统一管理所有子模块版本，并通过 Spring AI BOM 引入 `spring-ai.version=1.1.2`。
- **私有仓库/镜像**：仅声明了 `spring-milestones` 仓库用于获取 Spring 里程碑版本，未配置 Nexus/Artifactory 等私有源。
- **无锁文件**：项目不使用 `mvn dependency:tree` 生成的锁定文件或 vendor 机制，依赖解析由 Maven 本地仓库完成。

## 2. 关键文件与位置
- 根 POM：`pom.xml` — 定义 parent、modules、properties、dependencyManagement、pluginManagement、repositories。
- 各子模块 POM：`mcp-common/pom.xml`、`mcp-storage/pom.xml`、`mcp-security/pom.xml`、`mcp-registry/pom.xml`、`mcp-adapter/pom.xml`、`mcp-runtime/pom.xml`、`mcp-admin/pom.xml`、`mcp-gateway-app/pom.xml` — 仅声明自身依赖，不写版本号。
- 应用入口：`mcp-gateway-app/pom.xml` 通过 Spring Boot Maven Plugin 打包可执行 JAR，并排除 Lombok。

## 3. 架构与约定
- **分层依赖方向**：`mcp-common` → `mcp-storage` → `mcp-security` → `mcp-registry` → `mcp-adapter` / `mcp-runtime` → `mcp-admin` → `mcp-gateway-app`。上层模块依赖下层模块，避免循环依赖。
- **版本变量集中化**：`resilience4j.version=2.3.0`、`spring-ai.version=1.1.2` 在根 POM 的 `<properties>` 中统一定义，子模块通过 `${...}` 引用。
- **Lombok 编译期依赖**：所有模块将 Lombok 声明为 `provided` 作用域，仅在编译期生效，运行时不打包。
- **测试依赖隔离**：每个模块独立声明 `spring-boot-starter-test` 与 `reactor-test`，保持测试边界清晰。
- **第三方库按功能拆分**：如 Resilience4j 拆分为 `reactor`、`circuitbreaker`、`retry` 三个 artifact，按需引入。
- **数据库与迁移**：R2DBC + MySQL 驱动分离声明（`r2dbc-mysql` 编译期、`mysql-connector-j` runtime），Flyway 核心与 MySQL 方言分别引入。

## 4. 开发者应遵循的规则
- **禁止在子模块中硬编码版本**：所有第三方依赖版本必须在根 POM 的 `<properties>` 或 `<dependencyManagement>` 中统一定义。
- **保持依赖方向单向**：新增依赖时确保不会破坏现有模块间的依赖层次，禁止上层向下层反向依赖。
- **使用 `<scope>` 精确控制生命周期**：Lombok 用 `provided`，MySQL 驱动用 `runtime`，测试依赖用 `test`。
- **新增外部仓库需经评审**：当前仅允许 `spring-milestones`，引入新仓库需在根 POM 的 `<repositories>` 中显式声明。
- **升级依赖时同步检查传递冲突**：由于未使用 lockfile，升级后建议运行 `mvn dependency:tree -Dincludes=com.mcpgateway` 验证内部模块版本一致性。
- **Spring AI 相关依赖通过 BOM 引入**：不要直接指定 `spring-ai-*` 的版本，交由 BOM 管理以保证兼容。
