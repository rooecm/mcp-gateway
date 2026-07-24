---
kind: frontend_style
name: 基于 Bootstrap 5 + Thymeleaf 的轻量管理后台样式体系
category: frontend_style
scope:
    - '**'
source_files:
    - src/main/resources/templates/layout.html
    - src/main/resources/static/css/style.css
    - src/main/resources/static/js/app.js
---

## 系统/方法概述
前端采用 Thymeleaf 服务端模板与 Bootstrap 5（WebJar）作为 UI 框架，辅以少量手写 CSS 与原生 JavaScript，属于传统 Spring Boot 内嵌页面风格。

## 关键文件与包
- 布局模板：src/main/resources/templates/layout.html
- 业务页面：src/main/resources/templates/*.html（dashboard、apikeys、collections、tools、authorization、policies、import、login）
- 全局样式：src/main/resources/static/css/style.css
- 全局脚本：src/main/resources/static/js/app.js
- 依赖声明：pom.xml 中通过 WebJar 引入 bootstrap:5.3.3

## 架构与约定
1. 模板继承：所有页面通过 thymeleaf-layout-dialect 的 layout:fragment="content" 复用 layout.html 中的导航栏、CSRF meta 标签与资源引用。
2. UI 框架：统一通过 /webjars/bootstrap/5.3.3/css/bootstrap.min.css 和 bootstrap.bundle.min.js 提供栅格、卡片、表格、表单、Navbar 等基础样式与交互。
3. 自定义样式：style.css 仅覆盖极小范围——背景色、卡片间距、表格列不换行、状态色（active/revoked/disabled），遵循“尽量用 Bootstrap 类名，必要时追加少量自定义类”的策略。
4. 交互逻辑：app.js 提供统一的 CSRF 读取与 apiRequest(url, method, body) 封装；工具创建页根据协议选择动态显示/禁用 HTTP 或 MCP Native 字段，避免同名字段冲突。
5. 安全集成：CSRF token 由后端注入为 <meta> 标签，JS 侧自动附加到请求头，保持前后端安全约定一致。
6. 响应式策略：依赖 Bootstrap 5 的响应式栅格与 Navbar collapse，未编写额外媒体查询。

## 开发者应遵守的规则
- 优先使用 Bootstrap 5 内置类（如 card、table、form-control、btn-*、d-flex 等），仅在确实无法表达时再写自定义 CSS 类。
- 新增页面必须继承 layout.html，将内容放入 layout:fragment="content"，不要重复引入 Bootstrap 或定义 <nav>。
- AJAX 调用统一走 apiRequest，禁止绕过 CSRF meta 直接 fetch；需要额外 Header 时在 headers 对象上合并。
- 表单字段命名需区分协议分支：HTTP 字段加 .http-field 容器，MCP Native 字段加 .mcp-native-field 容器，以便 app.js 正确切换可见性与 disabled 状态。
- 状态展示使用语义化类名：status-active / status-revoked / status-disabled，便于后续主题扩展。
- 不引入新的前端构建流程：CSS/JS 直接放在 static/{css,js} 下，通过 Thymeleaf @{...} 路径引用，保持零构建依赖。