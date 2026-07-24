---
kind: build_system
name: Maven 单模块构建与 Docker Compose 编排
category: build_system
scope:
    - '**'
source_files:
    - pom.xml
    - docker-compose.yml
---

## 构建系统概览

本项目采用 **Maven 单模块** 构建体系，基于 Spring Boot 3.5.15 的 `spring-boot-starter-parent` 作为父 POM，通过 `spring-boot-maven-plugin` 打包为可执行 JAR。未引入 Makefile、Dockerfile、CI 流水线或脚本化构建流程，属于最小化的本地开发/演示工程。

### 核心构建配置

- **Java 版本**: 21（`java.version=21`）
- **Spring AI BOM**: 通过 `<dependencyManagement>` 导入 `spring-ai-bom:1.1.2` 统一管理 Spring AI 子组件版本
- **Resilience4j**: 在 properties 中集中声明 `resilience4j.version=2.3.0`，避免各依赖各自指定版本
- **Lombok**: 使用注解处理器路径方式集成，并在 `spring-boot-maven-plugin` 中排除打包

### 数据库迁移

- 使用 **Flyway**（`flyway-core`），SQL 迁移脚本位于 `src/main/resources/db/migration/`，按 `V1__init_schema.sql`、`V2__seed_data.sql` 命名规范递增

### 运行期依赖编排

- 根目录提供 `docker-compose.yml`，仅启动 Redis 7 Alpine 容器（启用 AOF 持久化），供集群会话与限流策略使用
- 应用默认内嵌 H2 内存数据库 + R2DBC，无需外部数据库即可启动

### 仓库镜像源

- 额外配置了 `spring-milestones` 仓库以获取 Spring AI 里程碑版本

### 缺失的构建能力

经全面检索，仓库中不存在以下常见构建工件：
- 无 `Makefile` / `build*.sh` / `mvnw` 等构建脚本
- 无 `Dockerfile`（仅 docker-compose 编排外部服务）
- 无 `.github/workflows`、`.gitlab-ci.yml`、`Jenkinsfile` 等 CI 配置
- 无 `sonar-project.properties` 等质量门禁配置
- 无多环境 profile 外的其他构建变体

这意味着当前项目定位为 **单机演示/原型**，所有构建与部署动作均依赖开发者本地 Maven + JDK 21 环境手动完成。

## 开发者约定

1. 新增依赖时优先放入 `<properties>` 集中声明版本号，或使用 Spring Boot/Spring AI BOM 管理
2. 数据库变更遵循 Flyway 命名规范，在 `db/migration/` 下追加新迁移脚本
3. 如需扩展构建流程，建议先在根目录补充 `Dockerfile` 与 `Makefile`，再逐步引入 CI 流水线