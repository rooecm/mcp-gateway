<script setup lang="tsx">
import { reactive, ref } from 'vue';
import { NButton, NTag } from 'naive-ui';
import { fetchDeleteCollection, fetchGetCollectionList } from '@/service/api';
import { defaultTransform, useNaivePaginatedTable, useTableOperate } from '@/hooks/common/table';
import { useAppStore } from '@/store/modules/app';
import { $t } from '@/locales';
import CollectionSearch from './modules/search.vue';
import CollectionOperateDrawer from './modules/operate-drawer.vue';
import ToolListModal from './modules/tool-list-modal.vue';

const appStore = useAppStore();

const statusTagMap: Record<Api.CollectionManage.CollectionStatus, NaiveUI.ThemeColor> = {
  ACTIVE: 'success',
  INACTIVE: 'default'
};

const searchParams: Api.CollectionManage.CollectionSearchParams = reactive({
  current: 1,
  size: 10,
  name: null,
  namespace: null,
  status: null
});

const { loading, data, columns, columnChecks, getData, getDataByPage, mobilePagination, scrollX } =
  useNaivePaginatedTable({
    api: () => fetchGetCollectionList(searchParams),
    transform: response => defaultTransform(response),
    onPaginationParamsChange: ({ page, pageSize }) => {
      searchParams.current = page;
      searchParams.size = pageSize;
    },
    columns: () => [
      { type: 'selection', align: 'center', width: 48 },
      { key: 'index', title: $t('common.index'), align: 'center', width: 64, render: (_, index) => index + 1 },
      { key: 'name', title: $t('page.collectionManage.name'), align: 'center', minWidth: 140 },
      { key: 'namespace', title: $t('page.collectionManage.namespace'), align: 'center', minWidth: 120 },
      { key: 'description', title: $t('page.collectionManage.description'), align: 'center', minWidth: 160 },
      {
        key: 'status',
        title: $t('page.collectionManage.status'),
        align: 'center',
        width: 90,
        render: row => (
          <NTag type={statusTagMap[row.status]} size="small">
            {row.status === 'ACTIVE'
              ? $t('page.collectionManage.statusType.active')
              : $t('page.collectionManage.statusType.inactive')}
          </NTag>
        )
      },
      { key: 'createdAt', title: $t('page.collectionManage.createdAt'), align: 'center', width: 180 },
      {
        key: 'operate',
        title: $t('common.operate'),
        align: 'center',
        width: 180,
        render: row => (
          <div class="flex-center gap-8px">
            <NButton type="info" ghost size="small" onClick={() => handleViewTools(row)}>
              {$t('page.collectionManage.tools')}
            </NButton>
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

const toolListVisible = ref(false);
const viewingCollection = ref<Api.CollectionManage.Collection | null>(null);

function handleViewTools(row: Api.CollectionManage.Collection) {
  viewingCollection.value = row;
  toolListVisible.value = true;
}

function handleDelete(id: number) {
  window.$dialog?.warning({
    title: $t('common.warning'),
    content: $t('common.confirmDelete'),
    positiveText: $t('common.confirm'),
    negativeText: $t('common.cancel'),
    onPositiveClick: async () => {
      const { error } = await fetchDeleteCollection(id);
      if (!error) {
        await onDeleted();
      }
    }
  });
}

async function handleBatchDelete() {
  const results = await Promise.all(checkedRowKeys.value.map(key => fetchDeleteCollection(Number(key))));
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
  searchParams.namespace = null;
  searchParams.status = null;
  getDataByPage(1);
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <CollectionSearch v-model:model="searchParams" @search="handleSearch" @reset="handleReset" />
    <NCard
      :title="$t('page.collectionManage.title')"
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
    <CollectionOperateDrawer
      v-model:visible="drawerVisible"
      :operate-type="operateType"
      :row-data="editingData"
      @submitted="getDataByPage"
    />
    <ToolListModal v-model:visible="toolListVisible" :collection="viewingCollection" />
  </div>
</template>

<style scoped></style>
