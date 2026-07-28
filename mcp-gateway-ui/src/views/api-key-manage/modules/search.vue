<script setup lang="ts">
import { computed } from 'vue';
import { $t } from '@/locales';

defineOptions({ name: 'ApiKeySearch' });

interface Emits {
  (e: 'search'): void;
  (e: 'reset'): void;
}

const emit = defineEmits<Emits>();

const model = defineModel<Api.ApiKeyManage.ApiKeySearchParams>('model', { required: true });

const statusOptions = computed<CommonType.Option<Api.ApiKeyManage.ApiKeyStatus>[]>(() => [
  { value: 'ACTIVE', label: $t('page.apiKeyManage.statusType.active') },
  { value: 'REVOKED', label: $t('page.apiKeyManage.statusType.revoked') }
]);
</script>

<template>
  <NCard :bordered="false" size="small" class="card-wrapper">
    <NCollapse>
      <NCollapseItem :title="$t('common.search')" name="search">
        <NForm :model="model" label-placement="left" :label-width="80">
          <NGrid responsive="screen" item-responsive :x-gap="8" :y-gap="8">
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.apiKeyManage.status')" path="status">
              <NSelect
                v-model:value="model.status"
                :options="statusOptions"
                :placeholder="$t('page.apiKeyManage.status')"
                clearable
              />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" class="justify-end">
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
