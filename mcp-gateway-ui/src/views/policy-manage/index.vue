<script setup lang="ts">
import { computed, h, reactive, ref } from 'vue';
import { NButton, NSpace, NTag } from 'naive-ui';
import { fetchDeletePolicy, fetchGetAllApiKeys, fetchGetPolicyList } from '@/service/api';
import { defaultTransform, useNaivePaginatedTable, useTableOperate } from '@/hooks/common/table';
import { $t } from '@/locales';
import PolicySearch from './modules/search.vue';
import PolicyOperateDrawer from './modules/operate-drawer.vue';

/** API Key 选项列表（用于 apiKeyId -> 名称映射与抽屉下拉选项） */
const apiKeyList = ref<Api.ApiKeyManage.ApiKeyOption[]>([]);

const apiKeyMap = computed(() => new Map(apiKeyList.value.map(item => [item.id, item.name])));

async function getApiKeys() {
  const { error, data: apiKeys } = await fetchGetAllApiKeys();
  if (!error) {
    apiKeyList.value = apiKeys;
  }
}

getApiKeys();

const typeTagMap: Record<Api.PolicyManage.PolicyType, NaiveUI.ThemeColor> = {
  RATE_LIMIT: 'info',
  IP_WHITELIST: 'warning',
  TOOL_ACCESS: 'primary',
  TIME_WINDOW: 'success'
};

const typeLabelMap: Record<Api.PolicyManage.PolicyType, () => string> = {
  RATE_LIMIT: () => $t('page.policyManage.typeOption.rateLimit'),
  IP_WHITELIST: () => $t('page.policyManage.typeOption.ipWhitelist'),
  TOOL_ACCESS: () => $t('page.policyManage.typeOption.toolAccess'),
  TIME_WINDOW: () => $t('page.policyManage.typeOption.timeWindow')
};

const searchParams: Api.PolicyManage.PolicySearchParams = reactive({
  current: 1,
  size: 10,
  name: null,
  type: null,
  enabled: null
});

const { loading, data, columns, columnChecks, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGetPolicyList(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: $t('common.index'), align: 'center', width: 64, render: (_, index) => index + 1 },
      { key: 'name', title: $t('page.policyManage.name'), align: 'center', minWidth: 140 },
      {
        key: 'type',
        title: $t('page.policyManage.type'),
        align: 'center',
        width: 130,
        render: row => h(NTag, { type: typeTagMap[row.type] }, { default: () => typeLabelMap[row.type]() })
      },
      {
        key: 'apiKeyId',
        title: $t('page.policyManage.apiKey'),
        align: 'center',
        minWidth: 140,
        render: row => {
          if (row.apiKeyId === null) {
            return h(NTag, { type: 'default' }, { default: () => $t('page.policyManage.globalPolicy') });
          }
          return apiKeyMap.value.get(row.apiKeyId) ?? row.apiKeyId;
        }
      },
      { key: 'priority', title: $t('page.policyManage.priority'), align: 'center', width: 90 },
      {
        key: 'enabled',
        title: $t('page.policyManage.enabled'),
        align: 'center',
        width: 100,
        render: row =>
          h(
            NTag,
            { type: row.enabled ? 'success' : 'default' },
            { default: () => (row.enabled ? $t('common.yesOrNo.yes') : $t('common.yesOrNo.no')) }
          )
      },
      { key: 'createdAt', title: $t('page.policyManage.createdAt'), align: 'center', minWidth: 170 },
      {
        key: 'operate',
        title: $t('common.operate'),
        align: 'center',
        width: 160,
        render: row => renderOperate(row)
      }
    ]
  });

const { drawerVisible, operateType, editingData, handleAdd, handleEdit, checkedRowKeys, onBatchDeleted, onDeleted } =
  useTableOperate(data, 'id', getData);

function renderOperate(row: Api.PolicyManage.Policy) {
  return h(
    NSpace,
    { justify: 'center' },
    {
      default: () => [
        h(
          NButton,
          { size: 'small', ghost: true, type: 'primary', onClick: () => handleEdit(row.id) },
          { default: () => $t('common.edit') }
        ),
        h(
          NButton,
          { size: 'small', ghost: true, type: 'error', onClick: () => handleDelete(row.id) },
          { default: () => $t('common.delete') }
        )
      ]
    }
  );
}

function handleDelete(id: number) {
  window.$dialog?.warning({
    title: $t('common.delete'),
    content: $t('common.confirmDelete'),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchDeletePolicy(id);
      if (!error) {
        await onDeleted();
      }
    }
  });
}

async function handleBatchDelete() {
  const results = await Promise.all(checkedRowKeys.value.map(key => fetchDeletePolicy(Number(key))));
  if (results.every(result => !result.error)) {
    await onBatchDeleted();
  } else {
    await getData();
  }
}

function handleSearch() {
  getDataByPage(1);
}

function handleReset() {
  searchParams.name = null;
  searchParams.type = null;
  searchParams.enabled = null;
  getDataByPage(1);
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <PolicySearch v-model:model="searchParams" @search="handleSearch" @reset="handleReset" />
    <NCard :title="$t('page.policyManage.title')" :bordered="false" size="small" class="card-wrapper">
      <template #header-extra>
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
        size="small"
        :scroll-x="scrollX"
        :loading="loading"
        remote
        :row-key="row => row.id"
        :pagination="mobilePagination"
      />
    </NCard>
    <PolicyOperateDrawer
      v-model:visible="drawerVisible"
      :operate-type="operateType"
      :row-data="editingData"
      :api-keys="apiKeyList"
      @submitted="getData"
    />
  </div>
</template>

<style scoped></style>
