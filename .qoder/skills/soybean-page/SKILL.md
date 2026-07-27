---
name: soybean-page
description: Generate standard CRUD management pages following Soybean Admin + Naive UI conventions. Use when the user needs to create new admin pages, refactor existing pages to Soybean style, or generate frontend code for entity management (list, search, create, edit, delete). Triggers on keywords like "新增页面", "管理页面", "CRUD页面", "重构前端", "Soybean页面".
---

# Soybean Admin + Naive UI 页面生成器

## 前置条件

生成代码前必须确认：
1. 读取 `.qoder/rules/soybean-naiveui-frontend.md` 规范文件
2. 确认业务实体名称、字段列表、后端 API 路径
3. 确认前端项目根目录位置（含 `src/views` 的目录）

## 生成流程

### Step 1: 收集实体信息

向用户确认以下信息（如未提供）：
- 实体名称（中英文），如：工具（Tool）
- 模块目录名（kebab-case），如：`tool`
- 字段列表：字段名、类型、中文名、是否必填、是否可搜索
- 后端 API 基础路径，如：`/manage/tools`
- 主键字段名（默认 `id`）

### Step 2: 生成类型声明

文件：`src/typings/api.d.ts`（追加到对应 namespace）

```typescript
declare namespace Api {
  namespace {ModuleName} {
    /** {实体中文名}搜索参数 */
    interface {Entity}SearchParams extends CommonType.RecordNullable<Api.Common.PaginatingQueryRecord> {
      // 可搜索字段（全部可选）
      name?: string | null;
      status?: string | null;
    }

    /** {实体中文名} */
    interface {Entity} {
      id: number;
      // 实体字段...
      createdAt: string;
      updatedAt: string | null;
    }

    /** {实体中文名}列表 */
    type {Entity}List = CommonType.PaginatingQueryRecord<{Entity}>;

    /** 新增/编辑{实体中文名}参数 */
    type {Entity}EditParams = CommonType.RecordNullable<Omit<{Entity}, 'id' | 'createdAt' | 'updatedAt'>>;
  }
}
```

### Step 3: 生成 API 接口

文件：`src/service/api/{module}.ts`

```typescript
/** 获取{实体中文名}列表 */
export function fetchGet{Entity}List(params?: Api.{Module}.{Entity}SearchParams) {
  return request<Api.{Module}.{Entity}List>({
    url: '{basePath}',
    method: 'get',
    params
  });
}

/** 获取{实体中文名}详情 */
export function fetchGet{Entity}Detail(id: number) {
  return request<Api.{Module}.{Entity}>({
    url: `{basePath}/${id}`,
    method: 'get'
  });
}

/** 新增{实体中文名} */
export function fetchCreate{Entity}(data: Api.{Module}.{Entity}EditParams) {
  return request<boolean>({
    url: '{basePath}',
    method: 'post',
    data
  });
}

/** 更新{实体中文名} */
export function fetchUpdate{Entity}(id: number, data: Api.{Module}.{Entity}EditParams) {
  return request<boolean>({
    url: `{basePath}/${id}`,
    method: 'put',
    data
  });
}

/** 删除{实体中文名} */
export function fetchDelete{Entity}(id: number) {
  return request<boolean>({
    url: `{basePath}/${id}`,
    method: 'delete'
  });
}

/** 批量删除{实体中文名} */
export function fetchBatchDelete{Entity}(ids: number[]) {
  return request<boolean>({
    url: `{basePath}/batch-delete`,
    method: 'delete',
    data: { ids }
  });
}
```

并在 `src/service/api/index.ts` 中追加 `export * from './{module}';`

### Step 4: 生成页面文件

目录：`src/views/{module}/`

#### 4.1 index.vue（页面入口）

```vue
<script setup lang="ts">
import { useNaivePaginatedTable, defaultTransform } from '@/hooks/common/table';
import { useTableOperate } from '@/hooks/common/table';
import { fetchGet{Entity}List, fetchDelete{Entity}, fetchBatchDelete{Entity} } from '@/service/api';
import { useTableSearch } from '@/hooks/business/use-table-search';
import Search from './modules/search.vue';
import OperateDrawer from './modules/operate-drawer.vue';

const searchParams: Api.{Module}.{Entity}SearchParams = reactive({
  current: 1,
  size: 10,
  // 搜索字段初始化为 null
});

const { loading, data, columns, columnChecks, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGet{Entity}List(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: $t('common.index'), width: 64, align: 'center', render: (_, index) => index + 1 },
      // 业务列...
      { key: 'operate', title: $t('common.operate'), align: 'center', width: 160, render: row => renderOperate(row) }
    ]
  });

const { drawerVisible, operateType, editingData, handleAdd, handleEdit, checkedRowKeys, onBatchDeleted, onDeleted } =
  useTableOperate(data, 'id', getData);

function renderOperate(row: Api.{Module}.{Entity}) {
  return h(NSpace, { justify: 'center' }, {
    default: () => [
      h(NButton, { size: 'small', ghost: true, type: 'primary', onClick: () => handleEdit(row.id) },
        { default: () => $t('common.edit') }),
      h(NButton, { size: 'small', ghost: true, type: 'error', onClick: () => handleDelete(row.id) },
        { default: () => $t('common.delete') })
    ]
  });
}

async function handleDelete(id: number) {
  window.$dialog.warning({
    title: $t('common.confirmDelete'),
    content: $t('common.deleteConfirm'),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchDelete{Entity}(id);
      if (!error) {
        window.$message.success($t('common.deleteSuccess'));
        await onDeleted();
      }
    }
  });
}

async function handleBatchDelete() {
  window.$dialog.warning({
    title: $t('common.confirmDelete'),
    content: $t('common.batchDeleteConfirm', { count: checkedRowKeys.value.length }),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchBatchDelete{Entity}(checkedRowKeys.value.map(Number));
      if (!error) {
        window.$message.success($t('common.deleteSuccess'));
        await onBatchDeleted();
      }
    }
  });
}

function handleSearch() {
  getDataByPage(1);
}

function handleReset() {
  // 重置搜索字段为 null
  getDataByPage(1);
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <Search v-model:model="searchParams" @search="handleSearch" @reset="handleReset" />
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
    <OperateDrawer
      v-model:visible="drawerVisible"
      :operate-type="operateType"
      :row-data="editingData"
      @submitted="getData"
    />
  </div>
</template>
```

#### 4.2 modules/search.vue（搜索组件）

```vue
<script setup lang="ts">
defineOptions({ name: '{EntityPascal}Search' });

interface Emits {
  (e: 'search'): void;
  (e: 'reset'): void;
}

const emit = defineEmits<Emits>();
const model = defineModel<Api.{Module}.{Entity}SearchParams>('model', { required: true });
</script>

<template>
  <NCard :bordered="false" size="small" class="card-wrapper">
    <NCollapse>
      <NCollapseItem :title="$t('common.search')" name="search">
        <NForm :model="model" label-placement="left" :label-width="80">
          <NGrid responsive="screen" item-responsive :x-gap="8" :y-gap="8">
            <!-- 每个搜索字段一个 NFormItemGi -->
            <NFormItemGi span="24 s:12 m:6" :label="'字段名'" path="fieldName">
              <NInput v-model:value="model.fieldName" :placeholder="'请输入'" clearable />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" class="justify-end">
              <NSpace class="w-full" justify="end">
                <NButton type="primary" ghost @click="emit('search')">
                  <template #icon><icon-ic-round-search /></template>
                  {{ $t('common.search') }}
                </NButton>
                <NButton @click="emit('reset')">
                  <template #icon><icon-ic-round-refresh /></template>
                  {{ $t('common.reset') }}
                </NButton>
              </NSpace>
            </NFormItemGi>
          </NGrid>
        </NForm>
      </NCollapseItem>
    </NCollapse>
  </NCard>
</template>
```

#### 4.3 modules/operate-drawer.vue（新增/编辑抽屉）

```vue
<script setup lang="ts">
import { ref, computed, watch } from 'vue';
import { useAppStore } from '@/store/modules/app';
import { fetchCreate{Entity}, fetchUpdate{Entity} } from '@/service/api';
import type { FormInst } from 'naive-ui';

defineOptions({ name: '{EntityPascal}OperateDrawer' });

interface Props {
  operateType: NaiveUI.TableOperateType;
  rowData?: Api.{Module}.{Entity} | null;
}

const props = defineProps<Props>();
const visible = defineModel<boolean>('visible', { default: false });

interface Emits {
  (e: 'submitted'): void;
}
const emit = defineEmits<Emits>();

const appStore = useAppStore();
const formRef = ref<HTMLElement & FormInst>();
const submitLoading = ref(false);

const title = computed(() =>
  props.operateType === 'add' ? $t('common.add') : $t('common.edit')
);

const model = ref<Api.{Module}.{Entity}EditParams>(createDefaultModel());

function createDefaultModel(): Api.{Module}.{Entity}EditParams {
  return {
    // 所有可编辑字段初始化为 null
  };
}

const rules = computed(() => ({
  // required 字段: { required: true, message: '请输入xxx', trigger: ['blur', 'input'] }
  // select 字段: { required: true, message: '请选择xxx', trigger: ['blur', 'change'] }
  // number 字段: { type: 'number', required: true, message: '请输入xxx', trigger: ['blur', 'change'] }
}));

watch(visible, () => {
  if (visible.value) {
    if (props.operateType === 'edit' && props.rowData) {
      model.value = { ...props.rowData };
    } else {
      model.value = createDefaultModel();
    }
  }
});

async function handleSubmit() {
  await formRef.value?.validate();
  submitLoading.value = true;
  try {
    const { error } =
      props.operateType === 'add'
        ? await fetchCreate{Entity}(model.value)
        : await fetchUpdate{Entity}(props.rowData!.id, model.value);
    if (!error) {
      window.$message.success(props.operateType === 'add' ? $t('common.addSuccess') : $t('common.updateSuccess'));
      visible.value = false;
      emit('submitted');
    }
  } finally {
    submitLoading.value = false;
  }
}
</script>

<template>
  <NDrawer v-model:show="visible" display-directive="show" :width="360">
    <NDrawerContent :title="title" :native-scrollbar="false" closable>
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="100">
        <!-- 每个可编辑字段一个 NFormItem -->
        <NFormItem :label="'字段名'" path="fieldName">
          <NInput v-model:value="model.fieldName" :placeholder="'请输入字段名'" />
        </NFormItem>
      </NForm>
      <template #footer>
        <NSpace :size="16">
          <NButton @click="visible = false">{{ $t('common.cancel') }}</NButton>
          <NButton type="primary" :loading="submitLoading" @click="handleSubmit">
            {{ $t('common.confirm') }}
          </NButton>
        </NSpace>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>
```

### Step 5: 生成国际化词条

在 `src/locales/langs/zh-cn.ts` 和 `en-us.ts` 中追加页面相关词条：

```typescript
// zh-cn
page: {
  {module}: {
    title: '{实体中文名}管理',
    fieldName: '字段名',
    // ...
  }
}
```

### Step 6: 验证清单

生成完成后逐项检查：

- [ ] 页面 template 只有一个根元素
- [ ] 所有列设置了 align + width/minWidth
- [ ] row-key 绑定稳定主键
- [ ] 搜索参数初始化为 null（RecordNullable）
- [ ] onPaginationParamsChange 同步了分页参数
- [ ] 表单 rules 的 trigger 类型正确（input/change/blur）
- [ ] NInputNumber 规则包含 type: 'number'
- [ ] 提交按钮绑定 :loading
- [ ] 删除操作使用 $dialog 二次确认
- [ ] 所有用户可见文本使用 $t()
- [ ] API 函数命名 fetch + 动词 + 实体名
- [ ] 类型声明在 Api namespace 对应模块下
- [ ] service/api/index.ts 已导出新模块
- [ ] 无硬编码颜色值（使用主题类名或 useThemeVars）
- [ ] 需要明暗区分的样式已添加 dark: 变体

## 字段类型到组件的映射

| 字段类型 | 组件 | 备注 |
|---------|------|------|
| 短文本 | NInput | clearable |
| 长文本 | NInput type="textarea" | :autosize="{ minRows: 2, maxRows: 4 }" |
| 数字 | NInputNumber | :min 约束，规则 type: 'number' |
| 枚举/状态 | NSelect | options 定义在 constants 中 |
| 布尔 | NSwitch | 规则 type: 'boolean' |
| 日期 | NDatePicker | value-format 统一 |
| 日期时间 | NDatePicker type="datetime" | |
| 多选 | NSelect multiple | 规则 type: 'array' |

## 表格列渲染规则

| 场景 | 渲染方式 |
|------|---------|
| 状态字段 | NTag（type 映射：ACTIVE→success, INACTIVE→default, ERROR→error） |
| 布尔字段 | NTag success/error 或 NSwitch（行内可编辑时） |
| 时间字段 | 直接显示 ISO 字符串或 dayjs 格式化 |
| 操作列 | h(NSpace) + NButton ghost small |
| 序号列 | render: (_, index) => index + 1 |

## 注意事项

1. 占位符 `{Entity}` = PascalCase 实体名，`{Module}` = PascalCase 模块名，`{module}` = kebab-case 模块目录名
2. 生成代码后必须运行 `pnpm typecheck` 验证类型
3. 路由无需手动配置，views 文件创建后自动生成
4. 如项目未集成 i18n，可直接使用中文字符串替代 $t()

## 路由与目录指引

1. 页面目录名即路由路径（kebab-case），如 `src/views/tool-manage/` → `/tool-manage`。
2. 多级路由用下划线扁平化：`src/views/system/user-manage/` 或 `src/views/system_user-manage/`。
3. 页面入口为 `index.vue`，私有组件放 `modules/` 子目录。
4. 页面 template 只能有一个根元素（Transition 要求）。
5. 需要缓存的页面在路由 meta 设置 `keepAlive: true`。
6. 页面跳转优先用 `useRouterPush()` 的 `routerPushByKey(key, { query })`。

## 图标使用指引

1. 按钮/菜单图标使用 iconify 静态写法：`<icon-mdi-plus class="text-16px" />`（前缀见 `VITE_ICON_PREFIX`）。
2. NaiveUI render 函数中的图标用 `useSvgIcon()` 的 `SvgIconVNode({ icon: 'mdi:edit', fontSize: 16 })`。
3. 本地 svg 图标放 `src/assets/svg-icon/`，用 `<icon-local-{name} />` 引用。
4. 图标颜色/大小通过 `color`/`font-size`（或 `text-*` 类）控制，禁止改 svg 内部属性。

## 请求使用指引

1. `request` 由 `createFlatRequest` 创建，调用返回 `{ error, data }` 扁平结构。
2. 判断成功用 `if (!error)`，`data` 即为泛型标注的类型。
3. API 函数必须显式传泛型：`request<Api.ToolManage.ToolList>({ ... })`。
4. 后端响应统一结构 `{ code, msg, data }`，成功 code 由 `VITE_SERVICE_SUCCESS_CODE` 配置。

## 主题使用指引

生成页面时必须遵循主题系统规范（详见 rules 第九章）：

1. **颜色获取方式**（按优先级）：
   - UnoCSS 主题类：`bg-primary`、`text-primary`、`bg-layout`、`bg-container`、`text-base_text`
   - Naive UI 组件自带主题（无需额外处理）
   - `useThemeVars()` 用于自定义元素的动态样式
2. **禁止**：硬编码 `#hex`/`rgb()` 颜色、组件内包裹 `NConfigProvider`、直接操作 CSS 变量
3. **暗黑模式**：自定义容器/文本需要明暗区分时，使用 `dark:` 前缀类（如 `class="bg-white dark:bg-#1c1c1c"`）
4. **卡片容器**：统一使用 `NCard :bordered="false" size="small" class="card-wrapper"`，背景色由主题自动控制
