<script setup lang="tsx">
import { computed, reactive, ref } from 'vue';
import { NButton, NTag } from 'naive-ui';
import { fetchDeleteTool, fetchGetAllCollections, fetchGetToolList } from '@/service/api';
import { defaultTransform, useNaivePaginatedTable, useTableOperate } from '@/hooks/common/table';
import { useAppStore } from '@/store/modules/app';
import { $t } from '@/locales';
import ToolSearch from './modules/search.vue';
import ToolOperateDrawer from './modules/operate-drawer.vue';

const appStore = useAppStore();

const collectionOptions = ref<Api.CollectionManage.CollectionOption[]>([]);

const collectionNameMap = computed(() => new Map(collectionOptions.value.map(item => [item.id, item.name])));

async function getCollectionOptions() {
  const { error, data } = await fetchGetAllCollections();
  if (!error) {
    collectionOptions.value = data;
  }
}

getCollectionOptions();

const protocolTagMap: Record<Api.ToolManage.ToolProtocol, NaiveUI.ThemeColor> = {
  HTTP: 'info',
  MCP_NATIVE: 'warning'
};

const statusTagMap: Record<Api.ToolManage.ToolStatus, NaiveUI.ThemeColor> = {
  ACTIVE: 'success',
  INACTIVE: 'default'
};

const searchParams: Api.ToolManage.ToolSearchParams = reactive({
  current: 1,
  size: 10,
  name: null,
  protocol: null,
  status: null
});

const { loading, data, columns, columnChecks, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGetToolList(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: $t('common.index'), align: 'center', width: 64, render: (_, index) => index + 1 },
      { key: 'name', title: $t('page.toolManage.name'), align: 'center', minWidth: 140 },
      { key: 'displayName', title: $t('page.toolManage.displayName'), align: 'center', minWidth: 120 },
      {
        key: 'protocol',
        title: $t('page.toolManage.protocol'),
        align: 'center',
        width: 110,
        render: row => (
          <NTag type={protocolTagMap[row.protocol]} size="small">
            {row.protocol === 'HTTP' ? $t('page.toolManage.protocolType.http') : $t('page.toolManage.protocolType.mcpNative')}
          </NTag>
        )
      },
      {
        key: 'status',
        title: $t('page.toolManage.status'),
        align: 'center',
        width: 90,
        render: row => (
          <NTag type={statusTagMap[row.status]} size="small">
            {row.status === 'ACTIVE' ? $t('page.toolManage.statusType.active') : $t('page.toolManage.statusType.inactive')}
          </NTag>
        )
      },
      {
        key: 'collectionIds',
        title: $t('page.toolManage.collections'),
        align: 'center',
        minWidth: 160,
        render: row => {
          if (!row.collectionIds?.length) {
            return null;
          }

          return (
            <div class="flex flex-wrap justify-center gap-4px">
              {row.collectionIds.map(id => (
                <NTag key={id} size="small" bordered={false}>
                  {collectionNameMap.value.get(id) ?? id}
                </NTag>
              ))}
            </div>
          );
        }
      },
      { key: 'timeoutMs', title: $t('page.toolManage.timeoutMs'), align: 'center', width: 110 },
      {
        key: 'operate',
        title: $t('common.operate'),
        align: 'center',
        width: 130,
        render: row => (
          <div class="flex-center gap-8px">
            <NButton type="primary" ghost size="small" onClick={() => handleEdit(row.id)}>
              {$t('common.edit')}
            </NButton>
            <NButton type="error" ghost size="small" onClick={() => handleDelete(row.id)}>
              {$t('common.delete')}
            </NButton>
          </div>
        )
      }
    ]
  });

const { drawerVisible, operateType, editingData, handleAdd, handleEdit, checkedRowKeys, onBatchDeleted, onDeleted } =
  useTableOperate(data, 'id', getData);

function handleDelete(id: number) {
  window.$dialog?.warning({
    title: $t('common.warning'),
    content: $t('common.confirmDelete'),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchDeleteTool(id);
      if (!error) {
        await onDeleted();
      }
    }
  });
}

async function handleBatchDelete() {
  const results = await Promise.all(checkedRowKeys.value.map(key => fetchDeleteTool(Number(key))));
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
  searchParams.protocol = null;
  searchParams.status = null;
  getDataByPage(1);
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <ToolSearch v-model:model="searchParams" @search="handleSearch" @reset="handleReset" />
    <NCard
      :title="$t('page.toolManage.title')"
      :bordered="false"
      size="small"
      class="sm:flex-1-hidden card-wrapper"
    >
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
        :flex-height="!appStore.isMobile"
        :scroll-x="scrollX"
        :loading="loading"
        remote
        :row-key="row => row.id"
        :pagination="mobilePagination"
        class="sm:h-full"
      />
    </NCard>
    <ToolOperateDrawer
      v-model:visible="drawerVisible"
      :operate-type="operateType"
      :row-data="editingData"
      :collection-options="collectionOptions"
      @submitted="getDataByPage"
    />
  </div>
</template>

<style scoped></style>
