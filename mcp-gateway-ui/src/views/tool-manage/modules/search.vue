<script setup lang="ts">
import { computed } from 'vue';
import type { SelectOption } from 'naive-ui';
import { $t } from '@/locales';

defineOptions({ name: 'ToolSearch' });

interface Emits {
  (e: 'search'): void;
  (e: 'reset'): void;
}

const emit = defineEmits<Emits>();

const model = defineModel<Api.ToolManage.ToolSearchParams>('model', { required: true });

const protocolOptions = computed<SelectOption[]>(() => [
  { label: $t('page.toolManage.protocolType.http'), value: 'HTTP' },
  { label: $t('page.toolManage.protocolType.mcpNative'), value: 'MCP_NATIVE' }
]);

const statusOptions = computed<SelectOption[]>(() => [
  { label: $t('page.toolManage.statusType.active'), value: 'ACTIVE' },
  { label: $t('page.toolManage.statusType.inactive'), value: 'INACTIVE' }
]);
</script>

<template>
  <NCard :bordered="false" size="small" class="card-wrapper">
    <NCollapse>
      <NCollapseItem :title="$t('common.search')" name="tool-search">
        <NForm :model="model" label-placement="left" :label-width="80">
          <NGrid responsive="screen" item-responsive :x-gap="8" :y-gap="8">
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.toolManage.name')" path="name">
              <NInput v-model:value="model.name" :placeholder="$t('page.toolManage.form.name')" clearable />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.toolManage.protocol')" path="protocol">
              <NSelect
                v-model:value="model.protocol"
                :options="protocolOptions"
                :placeholder="$t('page.toolManage.form.protocol')"
                clearable
              />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.toolManage.status')" path="status">
              <NSelect
                v-model:value="model.status"
                :options="statusOptions"
                :placeholder="$t('page.toolManage.form.status')"
                clearable
              />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6">
              <NSpace class="w-full" justify="end">
                <NButton type="primary" ghost @click="emit('search')">
                  <template #icon>
                    <icon-ic-round-search class="text-icon" />
                  </template>
                  {{ $t('common.search') }}
                </NButton>
                <NButton @click="emit('reset')">
                  <template #icon>
                    <icon-ic-round-refresh class="text-icon" />
                  </template>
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

<style scoped></style>
