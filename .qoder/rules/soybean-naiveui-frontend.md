# Soybean Admin + Naive UI 前端开发规范

生成或修改前端代码时，必须遵守以下规范。本规范基于 Soybean Admin 官方架构约定与 Naive UI 组件库最佳实践。

---

## 一、技术栈约束

### 环境要求

| 工具 | 最低版本 | 推荐版本 |
|------|---------|---------|
| Git | - | 最新（版本管理） |
| NodeJS | >=18.12.0 | 18.19.0 或更高 |
| pnpm | >=8.7.0 | 最新 |

### 技术栈

1. 框架：Vue 3（`<script setup lang="ts">` 组合式 API，禁止 Options API）。
2. 构建：Vite 6+，包管理器 pnpm（monorepo 架构）。
3. 状态管理：Pinia（setup store 写法）。
4. CSS 方案：UnoCSS 原子化 CSS（禁止新增全局自定义 CSS 类，优先使用原子类）。
5. UI 组件库：Naive UI（按需自动导入，禁止全量手动注册）。
6. 类型系统：TypeScript 严格模式，所有文件必须有完整类型标注。
7. 路由：Elegant Router 文件路由系统（路由由 `src/views` 目录文件自动生成）。
8. Mock：借助 Apifox 云端 mock 功能实现 mock 请求。

### 工程命令（npm scripts）

| 命令 | 说明 |
|------|------|
| `pnpm dev` | 本地运行（test 环境） |
| `pnpm dev:prod` | 本地运行（prod 环境） |
| `pnpm build` / `pnpm build:test` | 构建打包（prod / test 环境） |
| `pnpm gen-route` | 生成路由 |
| `pnpm lint` | eslint 检查并自动修复 |
| `pnpm typecheck` | vue 文件的 ts 检查（vue-tsc --noEmit --skipLibCheck） |
| `pnpm commit` | 提交代码（生成符合 Conventional Commits 的提交信息） |
| `pnpm cleanup` | 删除 node_modules、dist、pnpm-lock.yaml |
| `pnpm preview` | 本地预览构建后的 dist |
| `pnpm release` | 发布 |
| `pnpm update-pkg` | 更新依赖包 |

### sa 命令行工具

`sa` 命令由 `packages/scripts` 提供，npm scripts 中的 `cleanup`、`commit`、`gen-route`、`release`、`update-pkg` 均为其封装。完整子命令：

| 子命令 | 说明 |
|--------|------|
| `sa cleanup` | 删除目录：node_modules、dist 等 |
| `sa update-pkg` | 更新 package.json 依赖版本 |
| `sa git-commit` | 生成符合 Conventional Commits 标准的提交信息 |
| `sa git-commit-verify` | 验证 git 提交信息是否符合 Conventional Commits 标准 |
| `sa changelog` | 生成 changelog |
| `sa release` | 发布：更新版本、生成 changelog、提交代码 |
| `sa gen-route` | 生成路由 |

### Git Hooks（提交前校验）

1. 项目使用 `simple-git-hooks` 在提交前自动执行 lint 与 typecheck 校验（初始化命令 `pnpm prepare`）。
2. TypeScript 类型覆盖率 100%，提交前校验是保证代码质量的强制关卡，**不推荐移除**。
3. 临时跳过校验（仅特殊情况使用）：`git commit -m "message" --no-verify`。
4. 永久移除（不推荐）：删除 `package.json` 中 `simple-git-hooks` 的命令后重新执行 `simple-git-hooks`。

---

## 二、目录结构规范

### 项目整体结构

```
soybean-admin
├── .vscode/               # vscode 插件和设置（extensions.json、launch.json、settings.json）
├── build/                 # vite 构建相关配置和插件
│   ├── config/            # 构建打包配置（proxy.ts 网络请求代理）
│   └── plugins/           # 构建插件（router.ts、unocss.ts、unplugin.ts 自动导入）
├── packages/              # 子项目（monorepo 包）
│   ├── axios/             # 网络请求封装
│   ├── color-palette/     # 颜色调色板
│   ├── hooks/             # 组合式函数 hooks
│   ├── materials/         # 组件物料
│   ├── ofetch/            # 网络请求封装
│   ├── scripts/           # 脚本
│   ├── uno-preset/        # uno-preset 配置
│   └── utils/             # 工具函数
├── public/                # 公共目录（打包后在根目录，favicon.svg）
├── src/                   # 源码（见下方详细说明）
├── .editorconfig          # 统一编辑器配置
├── .env / .env.prod / .env.test  # 环境文件
├── eslint.config.js       # eslint flat 配置
├── index.html             # html 文件
├── package.json           # npm 依赖描述
├── pnpm-lock.yaml         # pnpm 依赖锁定
├── tsconfig.json          # TS 配置
├── uno.config.ts          # unocss 配置
└── vite.config.ts         # vite 配置
```

### src 目录结构

```
src/
├── assets/                # 静态资源
│   ├── imgs/              # 图片
│   └── svg-icon/          # 本地 svg 图标
├── components/            # 全局组件
│   ├── advanced/          # 高级组件（业务复合组件）
│   ├── common/            # 公共组件（通用 UI 组件）
│   └── custom/            # 自定义组件
├── constants/             # 常量（app.ts、business.ts、common.ts、reg.ts）
├── enums/                 # 枚举
├── hooks/                 # 组合式函数
│   ├── business/          # 业务 hooks（auth、captcha）
│   └── common/            # 通用 hooks（echarts、form、icon、router、table）
├── layouts/               # 布局组件
│   ├── base-layout/       # 基本布局（全局头部、多页签、侧边栏、底部）
│   ├── blank-layout/      # 空白布局（单个页面）
│   ├── context/           # 布局上下文状态
│   ├── hooks/             # 布局 hooks
│   └── modules/           # 布局模块（global-header、global-menu、global-sider、global-tab、theme-drawer 等）
├── locales/               # 国际化
│   ├── langs/             # 语言文件
│   ├── dayjs.ts           # dayjs 国际化配置
│   ├── locale.ts          # 语言文件汇总
│   └── naive.ts           # NaiveUI 国际化配置
├── plugins/               # 插件（assets.ts、dayjs.ts、iconify.ts、loading.ts、nprogress.ts）
├── router/                # vue 路由
│   ├── elegant/           # elegant-router 插件生成（禁止手动修改）
│   ├── guard/             # 路由守卫
│   ├── routes/            # 路由声明入口（builtin 内置路由、index 静态路由入口）
│   └── index.ts           # 路由插件入口
├── service/               # 网络请求
│   ├── api/               # 接口 api（按业务模块拆分文件）
│   └── request/           # 封装的请求函数
├── store/                 # pinia 状态管理
│   ├── modules/           # 模块（app、auth、route、tab、theme）
│   └── plugins/           # 状态管理插件
├── styles/                # 全局样式（css、scss）
├── theme/                 # 主题配置（settings.ts 默认及覆盖配置、vars.ts token 对应 css 变量）
├── typings/               # TS 类型声明（*.d.ts）
│   ├── api.d.ts           # 请求接口返回数据类型
│   ├── app.d.ts           # 应用相关类型
│   ├── common.d.ts        # 通用类型
│   ├── components.d.ts    # 自动导入组件类型
│   ├── elegant-router.d.ts# elegant-router 生成的路由声明
│   ├── env.d.ts           # 路由描述和请求环境类型
│   ├── global.d.ts        # 全局通用类型
│   ├── naive-ui.d.ts      # NaiveUI 类型
│   ├── router.d.ts        # Vue 路由描述类型
│   ├── storage.d.ts       # 本地缓存数据类型
│   └── union-key.d.ts     # 联合类型
├── utils/                 # 全局工具函数（纯函数，不含状态）
│   ├── common/            # 通用工具函数
│   ├── icon/              # 图标相关工具函数
│   ├── service/           # 请求服务配置相关工具函数
│   └── storage/           # 存储相关工具函数
├── views/                 # 页面（文件即路由）
│   ├── _builtin/          # 系统内置页面（登录、异常页等）
│   ├── home/              # 首页
│   └── manage/            # 系统管理
├── App.vue                # Vue 文件入口
└── main.ts                # 项目入口 TS 文件
```

### 页面目录规则

1. 页面放在 `src/views/{模块名}/` 下，目录名即路由路径（kebab-case）。
2. 页面入口文件为 `index.vue`，子页面使用嵌套目录。
3. 页面级私有组件放在页面目录下的 `modules/` 子目录中。
4. 页面 `.vue` 文件的 template 只能有一个根元素（Transition 动画要求）。
5. 多级菜单使用 `_` 前缀目录表示分组（不生成路由页面）。

---

## 三、路由规范

### 基本原则

1. 路由由 Elegant Router 插件根据 `src/views` 自动生成，禁止手动编辑 `src/router/elegant/` 目录。
2. 新增页面 = 新增 views 文件；删除路由 = 删除文件。
3. 快速创建路由文件使用命令：`pnpm gen-route`。

### 命名规则

1. 一级路由：小写 + 连字符，如 `demo`、`demo-page`。
2. 二级路由：层级用下划线 `_` 分隔，如 `demo2_child`。
3. 三级及以上：继续下划线分隔，如 `demo3_child_child`（推荐用下划线扁平化，避免文件夹层级过深）。
4. 手动创建时：每层文件夹名即路由名，文件夹下 `index.vue` 或 `[id].vue` 为路由组件。

### 目录结构规则

1. 单级路由：`views/about/index.vue` → `component: 'layout.base$view.about'`。
2. 二级路由：`views/list/home/index.vue` → 父级 `layout.base` + 子级 `view.list_home`，自动重定向到第一个子路由。
3. **禁止** `index.vue` 与子文件夹同级（如 `views/list/index.vue` + `views/list/detail/` 并存）。
4. `_` 前缀文件夹被忽略，其下文件聚合到上一级路由（如 `_error/403` → 路由 `403`）。
5. 参数路由：`[id].vue` → `/user/:id`，自动设置 `props: true`。

### 路由组件类型

| 类型 | 格式 | 说明 |
|------|------|------|
| 布局组件 | `layout.base` / `layout.blank` | 带公共部分布局 / 空白布局 |
| 页面组件 | `view.[RouteKey]` | 如 `view.home` |
| 混合组件 | `layout.base$view.[RouteKey]` | 单级路由专用，布局+页面组合 |

### 路由 meta 配置

可配置项：`title`、`i18nKey`、`roles`、`keepAlive`、`constant`、`icon`、`localIcon`、`order`、`href`、`hideInMenu`、`activeMenu`、`multiTab`、`fixedIndexInTab`、`query`、`isDev`。

- 不在菜单显示的页面必须设置 `hideInMenu: true`。
- 图标使用 Iconify 格式（如 `mdi:home`），从 https://icones.js.org 获取。
- `constant: true`：无需登录即可访问（常量路由）。
- `roles: string[]`：角色权限控制，匹配用户角色才允许进入。
- `href`：外链，路由守卫会以新窗口打开并停留当前页。

### 路由缓存

1. 基于 `keep-alive`，以组件 `name` 为缓存 key（插件自动注入 name）。
2. 需要缓存的页面设置 `meta.keepAlive: true`。
3. 所有路由已转换为二级结构，保证缓存正常工作。

### 路由守卫

守卫位于 `src/router/guard/`，包含三个独立守卫：
1. `createProgressGuard`：NProgress 顶部进度条。
2. `createRouteGuard`：登录校验、动态路由初始化、权限校验（核心）。
3. `createDocumentTitleGuard`：根据 meta 设置文档标题（i18nKey 优先走 $t）。

### 路由跳转

1. **推荐使用 `useRouterPush()` hook**，而非直接 `router.push`。
2. `routerPushByKey(key, { query, params })`：按路由 name 跳转。
3. `toLogin` / `redirectFromLogin`：登录页跳转与重定向。
4. 在 `setup` 外使用时需传入 `false`：`useRouterPush(false)`。

### 路由权限模式

1. 通过 `.env` 的 `VITE_AUTH_ROUTE_MODE` 切换：`static`（前端静态路由）/ `dynamic`（后端动态路由）。
2. 静态模式：路由表来自 `src/router/elegant/routes.ts`，权限靠 `meta.constant` / `meta.roles`。
3. 动态模式：路由表来自 `fetchGetConstantRoutes` + `fetchGetUserRoutes` 接口，后端按角色控制返回。

---

## 四、Service 层（API 请求）规范

### 请求实例

1. 请求实例由 `createFlatRequest` 创建（位于 `src/service/request/index.ts`），返回扁平结构 `{ error, data }`。
2. 禁止直接使用 axios/ofetch，统一使用项目封装的 `request<T>()`。
3. 后端响应统一类型 `App.Service.Response`：`{ code: string; msg: string; data: T }`。
4. 成功判断：`response.data.code === import.meta.env.VITE_SERVICE_SUCCESS_CODE`。

### 环境配置（.env）

| 配置项 | 说明 |
|--------|------|
| `VITE_SERVICE_SUCCESS_CODE` | 后端请求成功的 code |
| `VITE_SERVICE_LOGOUT_CODES` | 需退出登录的 code（逗号分隔） |
| `VITE_SERVICE_MODAL_LOGOUT_CODES` | 弹窗提醒退出的 code（逗号分隔） |
| `VITE_SERVICE_EXPIRED_TOKEN_CODES` | 需刷新 token 的 code（逗号分隔） |
| `VITE_SERVICE_BASE_URL` | 请求基础地址（.env.test / .env.prod） |
| `VITE_OTHER_SERVICE_BASE_URL` | 其他请求基础地址 |
| `VITE_HTTP_PROXY` | 是否开启代理（`Y`/`N`，仅开发环境生效） |

### 代理规则

1. 匹配字符串为 `/proxy-default/`（其他服务 `/proxy-{key}`），通过 `rewrite` 替换为实际地址。
2. 代理仅开发环境生效，由 `VITE_HTTP_PROXY` + `import.meta.env.DEV` 共同判断。

### API 函数规范

1. API 函数定义在 `src/service/api/{模块名}.ts`，并在 `src/service/api/index.ts` 统一导出。
2. 函数命名：`fetch` + 动词 + 资源名，如 `fetchGetToolList`、`fetchCreateTool`、`fetchUpdateTool`、`fetchDeleteTool`。
3. API 返回类型必须在 `src/typings/api.d.ts` 中声明，挂在 `Api` 命名空间下按模块分组。
4. 分页查询参数必须包含 `current`（页码）和 `size`（每页条数）。
5. 必须显式传入泛型参数标注响应数据类型。
6. 标准写法：

```typescript
/** 获取工具列表 */
export function fetchGetToolList(params?: Api.ToolManage.ToolSearchParams) {
  return request<Api.ToolManage.ToolList>({
    url: '/manage/tools',
    method: 'get',
    params
  });
}

/** 新增工具 */
export function fetchCreateTool(data: Api.ToolManage.ToolCreateParams) {
  return request<boolean>({
    url: '/manage/tools',
    method: 'post',
    data
  });
}
```

### 调用方式

```typescript
// createFlatRequest 返回 { error, data }
const { error, data } = await fetchGetToolList(searchParams);
if (!error) {
  // data 即为 Api.ToolManage.ToolList 类型
}
```

---

## 五、类型声明规范

1. 全局类型放在 `src/typings/` 下的 `.d.ts` 文件中，使用 `declare namespace` 组织。
2. API 相关类型统一在 `src/typings/api.d.ts` 的 `declare namespace Api` 中按模块声明。
3. 实体类型字段必须与后端 DTO 一一对应，使用 camelCase。
4. 分页结构统一使用：

```typescript
declare namespace Api {
  namespace ToolManage {
    /** 工具搜索参数 */
    interface ToolSearchParams extends CommonType.RecordNullable<Api.Common.PaginatingQueryRecord> {
      name?: string;
      protocol?: string;
      status?: string;
    }
    /** 工具列表 */
    type ToolList = CommonType.PaginatingQueryRecord<Tool>;
  }
}
```

---

## 六、Hooks 使用规范

### 表格页面必须使用以下 hooks 组合：

1. `useNaivePaginatedTable`：分页表格（数据获取、列管理、分页状态）。
2. `useNaiveTable`：非分页表格。
3. `useTableOperate`：增删改操作状态管理（抽屉/弹窗开关、编辑数据、删除回调）。
4. `defaultTransform`：标准分页响应转换。

### 标准表格页面结构：

```typescript
const searchParams: Api.ToolManage.ToolSearchParams = reactive({
  current: 1,
  size: 10,
  name: null,
  status: null
});

const { loading, data, columns, columnChecks, pagination, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGetToolList(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: '序号', width: 64, align: 'center', render: (_, index) => index + 1 },
      { key: 'name', title: '工具名称', align: 'center', minWidth: 120 }
    ]
  });

const { drawerVisible, operateType, editingData, handleAdd, handleEdit, checkedRowKeys, onBatchDeleted, onDeleted } =
  useTableOperate(data, 'id', getData);
```

### 关键规则：

- 筛选条件变化时调用 `getDataByPage(1)` 从第一页重新拉取。
- `onPaginationParamsChange` 中必须同步 page/pageSize 到 searchParams。
- `NDataTable` 的 `row-key` 必须绑定稳定的主键字段。

---

## 七、Naive UI 组件使用规范

### 通用规则

1. 组件通过 unplugin-vue-components 自动导入，模板中直接使用 `<n-button>` 等标签，无需手动 import。
2. 在 `h()` 渲染函数或 TS 逻辑中使用时，必须从 `naive-ui` 显式导入组件。
3. 主题通过 `NConfigProvider` 全局配置，禁止在组件内硬编码颜色值。
4. 自定义样式需要跟随主题时，使用 `useThemeVars()` 获取主题变量。
5. 暗黑模式通过 `darkTheme` 对象切换，由 theme store 统一管理。

### 表格（NDataTable）

1. 必须设置 `:remote="true"`（服务端分页场景）。
2. 必须绑定 `:loading`、`:columns`、`:data`、`:scroll-x`。
3. 列定义中操作列使用 `h()` 渲染按钮，按钮使用 `text` 类型 + `type` 区分语义。
4. 列必须设置 `align: 'center'` 和 `width`/`minWidth`（保证 scrollX 计算正确）。
5. 操作列按钮之间使用 `NDivider vertical` 分隔或使用 `NSpace`。

```typescript
{
  key: 'operate',
  title: '操作',
  align: 'center',
  width: 160,
  render: row => h(NSpace, { justify: 'center' }, {
    default: () => [
      h(NButton, { size: 'small', ghost: true, type: 'primary', onClick: () => handleEdit(row.id) }, { default: () => '编辑' }),
      h(NButton, { size: 'small', ghost: true, type: 'error', onClick: () => handleDelete(row.id) }, { default: () => '删除' })
    ]
  })
}
```

### 表单（NForm）

1. 表单必须绑定 `ref`、`:model`、`:rules`。
2. `label-placement="left"`，`label-width="auto"`（弹窗/抽屉表单统一左对齐标签）。
3. 校验规则：输入类 trigger 为 `['blur', 'input']`，选择类 trigger 为 `['blur', 'change']`。
4. `NInputNumber` 的校验规则必须加 `type: 'number'`。
5. 数组类型字段的校验规则必须加 `type: 'array'`。
6. 提交前必须调用 `formRef.value?.validate()` 校验通过后才发请求。

### 弹窗/抽屉

1. 新增/编辑统一使用 `NDrawer`（Soybean Admin 标准模式），配合 `useTableOperate` 的 `drawerVisible`。
2. 危险操作确认使用 `window.$dialog.warning()`（全局挂载的 dialog API）。
3. 轻提示使用 `window.$message.success()` / `window.$message.error()`。
4. 弹窗表单结构：头部标题 + 表单内容区 + 底部操作按钮（确认/取消）。

### 按钮

1. 主操作：`type="primary"`；危险操作：`type="error"`。
2. 表格行内操作按钮：`size="small" ghost`。
3. 提交按钮必须绑定 `:loading` 状态，防止重复提交。
4. 图标按钮使用 Iconify 图标类名（UnoCSS 集成）：`<div class="i-ph:plus-circle" />`。

### 布局

1. 页面内容使用 `NCard` 包裹，搜索区域与表格区域分为两个 `NCard`。
2. 间距使用 UnoCSS 原子类（`mb-16px`、`gap-12px`），禁止 magic number 的内联 style。
3. 响应式：使用 `mobilePagination` 适配移动端分页展示。

---

## 八、图标规范

### 渲染原理

1. Iconify 图标：基于 iconify 的 svg json 数据，通过 `unplugin-icons` 插件转换为 Vue 组件。
2. 本地 svg 图标：通过 `unplugin-icons` + `vite-plugin-svg-icons` 转换，svg 文件放在 `src/assets/svg-icon` 目录。
3. 修改 svg 源文件后需**重启项目**才能生效（已转换为静态资源）。

### 环境配置

| 配置项 | 说明 |
|--------|------|
| `VITE_ICON_PREFIX` | iconify 图标前缀（默认 `icon`） |
| `VITE_ICON_LOCAL_PREFIX` | 本地 svg 图标前缀，格式 `{VITE_ICON_PREFIX}-{local icon name}`（默认 `icon-local`） |

### 使用方式

1. **静态用法（template 中直接写）**：

```html
<!-- iconify：图标名 'mdi-emoticon' → 前缀 + 名称，连字符连接 -->
<icon-mdi-emoticon class="text-24px text-red" />

<!-- 本地 svg：文件名 'custom-icon.svg' -->
<icon-local-custom-icon class="text-24px text-red" />
```

2. **动态渲染（根据名称渲染）**：使用全局组件 `svg-icon`：

```html
<svg-icon icon="mdi-emoticon" class="text-24px" />
<svg-icon local-icon="custom-icon" style="font-size: 24px; color: #f00" />
<!-- 多个图标 -->
<svg-icon v-for="icon in icons" :key="icon" :icon="icon" />
```

3. **render 函数渲染（NaiveUI 图标场景）**：使用 `useSvgIcon` hook：

```typescript
import { useSvgIcon } from '@/hooks/common/icon';
const { SvgIconVNode } = useSvgIcon();

SvgIconVNode({ icon: 'ant-design:close-outlined', fontSize: 18 }); // iconify
SvgIconVNode({ localIcon: 'custom-icon' }); // 本地 svg
```

### 强制规则

1. 图标样式通过 `color` 和 `font-size`（或 class 的 `text-*`）控制，禁止硬编码 svg 内部属性。
2. 查找图标：https://icones.js.org/ 或 VSCode 插件 Icônes / Iconify IntelliSense。
3. 路由 meta 的 `icon` 字段使用 iconify 名称（如 `mdi:home`），`localIcon` 使用本地 svg 文件名。
4. 离线图标集合通过 `addCollection`（`@iconify/vue`）+ `@iconify/json` 数据引入。

---

## 九、主题系统规范

Soybean Admin 的主题系统分为两部分：**Naive UI 组件库主题** + **UnoCSS 主题**，由统一的主题配置层控制两者，确保全局风格一致。

### 架构原理

1. 定义主题配置变量（`App.Theme.ThemeSetting`）：主题颜色、布局参数等。
2. 通过配置产出 Naive UI 的 `themeOverrides`（组件库主题变量）。
3. 通过配置产出主题 tokens（`App.Theme.ThemeToken`），衍生为 CSS 变量注入 `<html>`，再传递给 UnoCSS。

### 关键文件

| 文件 | 职责 |
|------|------|
| `src/typings/app.d.ts` | `App.Theme.ThemeSetting`、`App.Theme.ThemeToken` 类型定义 |
| `src/theme/settings.ts` | `themeSettings`（默认配置）+ `overrideThemeSettings`（版本覆盖更新） |
| `src/theme/vars.ts` | `themeVars`：tokens 到 CSS 变量的映射声明 |
| `src/store/modules/theme/shared.ts` | `createThemeToken()`：生成亮色/暗色 tokens |
| `src/store/modules/theme/index.ts` | theme store：管理主题状态、暗黑模式切换 |
| `uno.config.ts` | 将 `themeVars` 注入 UnoCSS theme |

### 主题 Tokens 与 CSS 变量

初始化时在 `<html>` 上生成以下 CSS 变量：

```
--nprogress-color      # 顶部进度条颜色（= primary）
--container-bg-color   # 容器背景色（亮: 255,255,255 / 暗: 28,28,28）
--layout-bg-color      # 布局背景色（亮: 247,250,252 / 暗: 18,18,18）
--inverted-bg-color    # 反转背景色（0,20,40）
--base-text-color      # 基础文本色（亮: 31,31,31 / 暗: 224,224,224）
--header-box-shadow    # 头部阴影
--sider-box-shadow     # 侧边栏阴影
--tab-box-shadow       # 标签页阴影
```

另有调色板变量（primary 及其各阶色）由 `createThemePaletteColors` 生成。

### 强制规则

1. **禁止硬编码颜色值**：所有颜色必须通过主题系统获取，禁止在组件中写死 `#xxx` 或 `rgb()`。
2. **UnoCSS 主题类优先**：使用 `bg-primary`、`text-primary`、`bg-layout`、`bg-container`、`text-base_text` 等主题类名。
3. **暗黑模式适配**：需要区分明暗的样式使用 `dark:` 前缀变体（如 `dark:bg-#1c1c1c`），html 添加 `class="dark"` 时自动生效（`presetUno({ dark: 'class' })`）。
4. **自定义元素跟随主题**：非 Naive UI 的自定义元素需要跟随主题时，使用 `useThemeVars()` 获取当前主题变量：

```typescript
import { useThemeVars } from 'naive-ui';
const themeVars = useThemeVars();
// themeVars.value.primaryColor / themeVars.value.cardColor / themeVars.value.textColorBase
```

5. **主题切换只通过 theme store**：禁止直接操作 DOM 或手动修改 CSS 变量，统一由 `useThemeStore()` 管理。
6. **新增 token 必须双模式覆盖**：扩展 `ThemeToken` 时，必须同时在 `createThemeToken()` 中提供亮色和暗色值。
7. **主题配置修改方式**：
   - 开发阶段：直接修改 `src/theme/settings.ts` 中的 `themeSettings`（开发模式不缓存）。
   - 生产发版：通过 `overrideThemeSettings` 覆盖更新（生产模式缓存在 localStorage）。
8. **NConfigProvider 全局唯一**：根布局中通过 `NConfigProvider` 统一注入 `theme`（darkTheme/null）和 `themeOverrides`，禁止在子组件中重复包裹。

### 常用主题变量速查

| 变量 | 用途 |
|------|------|
| `primaryColor` | 品牌主色（按钮、链接、选中态） |
| `primaryColorHover` | 主色悬停态 |
| `textColorBase` | 基础文本色 |
| `textColor2` / `textColor3` | 次要/辅助文本色 |
| `cardColor` | 卡片/面板背景色 |
| `modalColor` | 弹窗背景色 |
| `borderColor` | 边框色 |
| `dividerColor` | 分割线色 |
| `borderRadius` | 圆角半径 |
| `successColor` / `warningColor` / `errorColor` / `infoColor` | 语义色 |

### 组件库主题应用（App.vue）

Naive UI 主题由 `getNaiveTheme(colors)` 产出 `GlobalThemeOverrides`（common 色板 + LoadingBar 颜色），在根组件统一应用：

```vue
<template>
  <NConfigProvider
    :theme="naiveDarkTheme"
    :theme-overrides="themeStore.naiveTheme"
    :locale="naiveLocale"
    :date-locale="naiveDateLocale"
    class="h-full"
  >
    <AppProvider>
      <RouterView class="bg-layout" />
    </AppProvider>
  </NConfigProvider>
</template>
```

- `naiveDarkTheme`：暗黑模式时为 `darkTheme`，亮色为 `null`。
- `RouterView` 使用 `bg-layout` 类跟随布局背景主题。
- 代码位置：`src/App.vue`、`src/store/modules/theme/shared.ts`。

### 系统加载（Loading）

1. 初始化加载动画由 `setupLoading()` 实现（`src/plugins/loading.ts`），以纯 HTML 方式注入 `#app`。
2. 动画颜色基于 localStorage 中的 `themeColor` 动态生成（`--primary-color` CSS 变量）。
3. 包含 SystemLogo + 旋转点阵 + 系统标题，标题走 `$t('system.title')`。
4. 在 `main.ts` 中挂载前调用：`setupLoading(); app.mount('#app');`。

### 系统 Logo

1. 由 `SystemLogo` 组件实现（`src/components/common/system-logo.vue`），内部渲染 `<icon-local-logo />`。
2. Logo 本质是本地 svg 图标（`src/assets/svg-icon/logo.svg`），遵循本地图标渲染原理。
3. 可通过 props 控制样式，颜色使用 `text-primary` 跟随主题。

---

## 十、页面组件编写规范

### 标准 CRUD 页面结构（index.vue）：

```vue
<script setup lang="ts">
// 1. 导入（hooks、api、类型）
// 2. 搜索参数 reactive
// 3. useNaivePaginatedTable 表格配置
// 4. useTableOperate 操作状态
// 5. 搜索/重置方法
// 6. 删除方法（$dialog 确认）
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <!-- 搜索卡片 -->
    <NCard :bordered="false" size="small" class="card-wrapper">
      <!-- 搜索表单 -->
    </NCard>
    <!-- 表格卡片 -->
    <NCard :bordered="false" size="small" class="card-wrapper">
      <template #header>
        <TableHeaderOperation
          v-model:columns="columnChecks"
          :disabled-delete="checkedRowKeys.length === 0"
          :loading="loading"
          @add="handleAdd"
          @delete="handleBatchDelete"
          @refresh="getData"
        />
      </template>
      <NDataTable
        v-model:checked-row-keys="checkedRowKeys"
        :columns="columns"
        :data="data"
        :loading="loading"
        :pagination="mobilePagination"
        :scroll-x="scrollX"
        remote
        :row-key="row => row.id"
      />
    </NCard>
    <!-- 操作抽屉 -->
    <OperateDrawer v-model:visible="drawerVisible" :operate-type="operateType" :row-data="editingData" @submitted="getData" />
  </div>
</template>
```

### 组件拆分规则：

1. 搜索区域：`modules/search.vue`（emit `search` 和 `reset` 事件）。
2. 操作抽屉/弹窗：`modules/operate-drawer.vue`（props: `visible`、`operateType`、`rowData`；emit: `submitted`）。
3. 页面入口 `index.vue` 只负责组装，不包含表单细节逻辑。

### 命名规范：

1. 组件文件：kebab-case（`operate-drawer.vue`、`search.vue`）。
2. 组合式函数：`use` 前缀 + PascalCase（`useTableSearch`）。
3. 常量：UPPER_SNAKE_CASE。
4. 事件：kebab-case（`@submitted`、`@update:visible`）。

---

## 十一、Store 规范

1. Store 文件放在 `src/store/modules/{模块名}.ts`。
2. 使用 setup store 写法（`defineStore('模块名', () => { ... })`）。
3. Store 只管理全局共享状态（auth、theme、route、tab、app），页面级状态留在组件内。
4. 需要持久化的状态使用 `localStorage` 工具函数（`localStg`）手动管理。

---

## 十二、国际化规范

1. 所有用户可见文本必须走 i18n（`$t('page.xxx.yyy')`）。
2. 语言文件在 `src/locales/langs/` 下按语言分文件。
3. 路由标题通过 meta 的 `i18nKey` 关联。
4. 表格列标题使用 `$t()` 时，语言切换后由 hook 自动 `reloadColumns()`。

---

## 十三、代码质量

1. ESLint + Prettier 强制格式化，提交前自动检查（simple-git-hooks）。
2. TypeScript 严格检查：`pnpm typecheck`（vue-tsc --noEmit）。
3. 禁止 `any` 类型逃逸，必须显式标注泛型参数。
4. 禁止 `console.log` 残留（调试后删除）。
5. Git 提交信息遵循 Conventional Commits 规范（使用 `pnpm commit`）。
