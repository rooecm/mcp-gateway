<script setup lang="ts">
import { computed, h, reactive, ref } from 'vue';
import { NButton, NSpace, NTag } from 'naive-ui';
import { fetchDeleteApiKey, fetchGetAllClients, fetchGetApiKeyList, fetchRevokeApiKey } from '@/service/api';
import { defaultTransform, useNaivePaginatedTable, useTableOperate } from '@/hooks/common/table';
import { $t } from '@/locales';
import ApiKeySearch from './modules/search.vue';
import ApiKeyOperateDrawer from './modules/operate-drawer.vue';

/** 客户端列表（用于 clientId -> 名称映射与抽屉下拉选项） */
const clientList = ref<Api.ClientManage.Client[]>([]);

const clientMap = computed(() => new Map(clientList.value.map(item => [item.id, item.name])));

async function getClients() {
  const { error, data: clients } = await fetchGetAllClients();
  if (!error) {
    clientList.value = clients;
  }
}

getClients();

const statusTagMap: Record<Api.ApiKeyManage.ApiKeyStatus, NaiveUI.ThemeColor> = {
  ACTIVE: 'success',
  REVOKED: 'error'
};

function statusLabel(status: Api.ApiKeyManage.ApiKeyStatus) {
  return status === 'ACTIVE' ? $t('page.apiKeyManage.statusType.active') : $t('page.apiKeyManage.statusType.revoked');
}

const searchParams: Api.ApiKeyManage.ApiKeySearchParams = reactive({
  current: 1,
  size: 10,
  status: null
});

const { loading, data, columns, columnChecks, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGetApiKeyList(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: $t('common.index'), align: 'center', width: 64, render: (_, index) => index + 1 },
      { key: 'id', title: 'ID', align: 'center', width: 80 },
      { key: 'name', title: $t('page.apiKeyManage.name'), align: 'center', minWidth: 140 },
      {
        key: 'clientId',
        title: $t('page.apiKeyManage.client'),
        align: 'center',
        minWidth: 140,
        render: row => clientMap.value.get(row.clientId) ?? row.clientId
      },
      {
        key: 'status',
        title: $t('page.apiKeyManage.status'),
        align: 'center',
        width: 100,
        render: row => h(NTag, { type: statusTagMap[row.status] }, { default: () => statusLabel(row.status) })
      },
      {
        key: 'expiresAt',
        title: $t('page.apiKeyManage.expiresAt'),
        align: 'center',
        minWidth: 170,
        render: row => row.expiresAt ?? '-'
      },
      { key: 'createdAt', title: $t('page.apiKeyManage.createdAt'), align: 'center', minWidth: 170 },
      {
        key: 'operate',
        title: $t('common.operate'),
        align: 'center',
        width: 220,
        render: row => renderOperate(row)
      }
    ]
  });

const { drawerVisible, operateType, editingData, handleAdd, handleEdit, checkedRowKeys, onBatchDeleted, onDeleted } =
  useTableOperate(data, 'id', getData);

function renderOperate(row: Api.ApiKeyManage.ApiKey) {
  const buttons = [
    h(
      NButton,
      { size: 'small', ghost: true, type: 'primary', onClick: () => handleEdit(row.id) },
      { default: () => $t('common.edit') }
    )
  ];

  if (row.status === 'ACTIVE') {
    buttons.push(
      h(
        NButton,
        { size: 'small', ghost: true, type: 'warning', onClick: () => handleRevoke(row.id) },
        { default: () => $t('page.apiKeyManage.revoke') }
      )
    );
  }

  buttons.push(
    h(
      NButton,
      { size: 'small', ghost: true, type: 'error', onClick: () => handleDelete(row.id) },
      { default: () => $t('common.delete') }
    )
  );

  return h(NSpace, { justify: 'center' }, { default: () => buttons });
}

function handleRevoke(id: number) {
  window.$dialog?.warning({
    title: $t('page.apiKeyManage.revoke'),
    content: $t('page.apiKeyManage.revokeConfirm'),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchRevokeApiKey(id);
      if (!error) {
        window.$message?.success($t('page.apiKeyManage.revokeSuccess'));
        await getData();
      }
    }
  });
}

function handleDelete(id: number) {
  window.$dialog?.warning({
    title: $t('common.delete'),
    content: $t('common.confirmDelete'),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchDeleteApiKey(id);
      if (!error) {
        await onDeleted();
      }
    }
  });
}

async function handleBatchDelete() {
  const results = await Promise.all(checkedRowKeys.value.map(key => fetchDeleteApiKey(Number(key))));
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
  searchParams.status = null;
  getDataByPage(1);
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <ApiKeySearch v-model:model="searchParams" @search="handleSearch" @reset="handleReset" />
    <NCard :title="$t('page.apiKeyManage.title')" :bordered="false" size="small" class="card-wrapper">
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
    <ApiKeyOperateDrawer
      v-model:visible="drawerVisible"
      :operate-type="operateType"
      :row-data="editingData"
      :clients="clientList"
      @submitted="getData"
      @client-created="getClients"
    />
  </div>
</template>

<style scoped></style>
