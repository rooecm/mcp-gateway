<script setup lang="ts">
import { computed } from 'vue';
import type { SelectOption } from 'naive-ui';
import { $t } from '@/locales';

defineOptions({ name: 'CollectionSearch' });

interface Emits {
  (e: 'search'): void;
  (e: 'reset'): void;
}

const emit = defineEmits<Emits>();

const model = defineModel<Api.CollectionManage.CollectionSearchParams>('model', { required: true });

const statusOptions = computed<SelectOption[]>(() => [
  { label: $t('page.collectionManage.statusType.active'), value: 'ACTIVE' },
  { label: $t('page.collectionManage.statusType.inactive'), value: 'INACTIVE' }
]);
</script>

<template>
  <NCard :bordered="false" size="small" class="card-wrapper">
    <NCollapse>
      <NCollapseItem :title="$t('common.search')" name="collection-search">
        <NForm :model="model" label-placement="left" :label-width="80">
          <NGrid responsive="screen" item-responsive :x-gap="8" :y-gap="8">
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.collectionManage.name')" path="name">
              <NInput v-model:value="model.name" :placeholder="$t('page.collectionManage.form.name')" clearable />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.collectionManage.namespace')" path="namespace">
              <NInput
                v-model:value="model.namespace"
                :placeholder="$t('page.collectionManage.form.namespace')"
                clearable
              />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.collectionManage.status')" path="status">
              <NSelect
                v-model:value="model.status"
                :options="statusOptions"
                :placeholder="$t('page.collectionManage.form.status')"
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
