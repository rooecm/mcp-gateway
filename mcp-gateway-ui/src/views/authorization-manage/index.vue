<script setup lang="ts">
import { computed, h, reactive, ref } from 'vue';
import { NButton, NSpace } from 'naive-ui';
import {
  fetchDeleteAuthorization,
  fetchGetAllClients,
  fetchGetAllCollections,
  fetchGetAuthorizationList
} from '@/service/api';
import { defaultTransform, useNaivePaginatedTable, useTableOperate } from '@/hooks/common/table';
import { $t } from '@/locales';
import AuthorizationSearch from './modules/search.vue';
import AuthorizationOperateDrawer from './modules/operate-drawer.vue';

/** 客户端列表（用于 clientId -> 名称映射与下拉选项） */
const clientList = ref<Api.ClientManage.Client[]>([]);

const clientMap = computed(() => new Map(clientList.value.map(item => [item.id, item.name])));

async function getClients() {
  const { error, data: clients } = await fetchGetAllClients();
  if (!error) {
    clientList.value = clients;
  }
}

getClients();

/** 集合列表（用于 collectionId -> 名称映射与下拉选项） */
const collectionList = ref<Api.CollectionManage.CollectionOption[]>([]);

const collectionMap = computed(() => new Map(collectionList.value.map(item => [item.id, item.name])));

async function getCollections() {
  const { error, data: collections } = await fetchGetAllCollections();
  if (!error) {
    collectionList.value = collections;
  }
}

getCollections();

const searchParams: Api.AuthorizationManage.AuthorizationSearchParams = reactive({
  current: 1,
  size: 10,
  clientId: null,
  collectionId: null
});

const { loading, data, columns, columnChecks, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGetAuthorizationList(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: $t('common.index'), align: 'center', width: 64, render: (_, index) => index + 1 },
      { key: 'id', title: 'ID', align: 'center', width: 80 },
      {
        key: 'clientId',
        title: $t('page.authorizationManage.client'),
        align: 'center',
        minWidth: 140,
        render: row => clientMap.value.get(row.clientId) ?? row.clientId
      },
      {
        key: 'collectionId',
        title: $t('page.authorizationManage.collection'),
        align: 'center',
        minWidth: 140,
        render: row => collectionMap.value.get(row.collectionId) ?? row.collectionId
      },
      {
        key: 'grantedBy',
        title: $t('page.authorizationManage.grantedBy'),
        align: 'center',
        minWidth: 120,
        render: row => row.grantedBy ?? '-'
      },
      { key: 'grantedAt', title: $t('page.authorizationManage.grantedAt'), align: 'center', minWidth: 170 },
      {
        key: 'operate',
        title: $t('common.operate'),
        align: 'center',
        width: 120,
        render: row => renderOperate(row)
      }
    ]
  });

const { drawerVisible, operateType, handleAdd, checkedRowKeys, onBatchDeleted, onDeleted } = useTableOperate(
  data,
  'id',
  getData
);

function renderOperate(row: Api.AuthorizationManage.Authorization) {
  return h(
    NSpace,
    { justify: 'center' },
    {
      default: () => [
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
      const { error } = await fetchDeleteAuthorization(id);
      if (!error) {
        await onDeleted();
      }
    }
  });
}

async function handleBatchDelete() {
  const results = await Promise.all(checkedRowKeys.value.map(key => fetchDeleteAuthorization(Number(key))));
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
  searchParams.clientId = null;
  searchParams.collectionId = null;
  getDataByPage(1);
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <AuthorizationSearch
      v-model:model="searchParams"
      :clients="clientList"
      :collections="collectionList"
      @search="handleSearch"
      @reset="handleReset"
    />
    <NCard :title="$t('page.authorizationManage.title')" :bordered="false" size="small" class="card-wrapper">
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
    <AuthorizationOperateDrawer
      v-model:visible="drawerVisible"
      :operate-type="operateType"
      :clients="clientList"
      :collections="collectionList"
      @submitted="getData"
    />
  </div>
</template>

<style scoped></style>
