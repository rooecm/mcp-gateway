<script setup lang="tsx">
import { computed, ref, watch } from 'vue';
import type { DataTableColumns } from 'naive-ui';
import { NTag } from 'naive-ui';
import { fetchGetCollectionTools } from '@/service/api';
import { $t } from '@/locales';

defineOptions({ name: 'ToolListModal' });

interface Props {
  /** the collection whose tools will be displayed */
  collection: Api.CollectionManage.Collection | null;
}

const props = defineProps<Props>();

const visible = defineModel<boolean>('visible', { default: false });

const loading = ref(false);
const tools = ref<Api.CollectionManage.CollectionTool[]>([]);

const title = computed(() =>
  props.collection ? `${$t('page.collectionManage.toolList')} - ${props.collection.name}` : $t('page.collectionManage.toolList')
);

const protocolTagMap: Record<Api.ToolManage.ToolProtocol, NaiveUI.ThemeColor> = {
  HTTP: 'info',
  MCP_NATIVE: 'warning'
};

const statusTagMap: Record<Api.ToolManage.ToolStatus, NaiveUI.ThemeColor> = {
  ACTIVE: 'success',
  INACTIVE: 'default'
};

const columns: DataTableColumns<Api.CollectionManage.CollectionTool> = [
  {
    key: 'index',
    title: $t('common.index'),
    align: 'center',
    width: 64,
    render: (_, index) => index + 1
  },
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
  { key: 'description', title: $t('page.toolManage.description'), align: 'center', minWidth: 160 }
];

async function getTools(collectionId: number) {
  loading.value = true;
  const { error, data } = await fetchGetCollectionTools(collectionId);
  tools.value = !error && data ? data : [];
  loading.value = false;
}

watch(visible, value => {
  if (value && props.collection) {
    getTools(props.collection.id);
  } else if (!value) {
    tools.value = [];
  }
});
</script>

<template>
  <NModal v-model:show="visible" preset="card" :title="title" class="w-760px">
    <NDataTable
      :columns="columns"
      :data="tools"
      size="small"
      :loading="loading"
      :max-height="420"
      :row-key="row => row.id"
    />
  </NModal>
</template>

<style scoped></style>
