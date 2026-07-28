<script setup lang="ts">
import { computed } from 'vue';
import { $t } from '@/locales';

defineOptions({ name: 'AuthorizationSearch' });

interface Props {
  /** client options for select */
  clients: Api.ClientManage.Client[];
  /** collection options for select */
  collections: Api.CollectionManage.CollectionOption[];
}

const props = defineProps<Props>();

interface Emits {
  (e: 'search'): void;
  (e: 'reset'): void;
}

const emit = defineEmits<Emits>();

const model = defineModel<Api.AuthorizationManage.AuthorizationSearchParams>('model', { required: true });

const clientOptions = computed<CommonType.Option<number>[]>(() =>
  props.clients.map(item => ({ value: item.id, label: item.name }))
);

const collectionOptions = computed<CommonType.Option<number>[]>(() =>
  props.collections.map(item => ({ value: item.id, label: item.name }))
);
</script>

<template>
  <NCard :bordered="false" size="small" class="card-wrapper">
    <NCollapse>
      <NCollapseItem :title="$t('common.search')" name="search">
        <NForm :model="model" label-placement="left" :label-width="80">
          <NGrid responsive="screen" item-responsive :x-gap="8" :y-gap="8">
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.authorizationManage.client')" path="clientId">
              <NSelect
                v-model:value="model.clientId"
                :options="clientOptions"
                :placeholder="$t('page.authorizationManage.form.client')"
                clearable
              />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.authorizationManage.collection')" path="collectionId">
              <NSelect
                v-model:value="model.collectionId"
                :options="collectionOptions"
                :placeholder="$t('page.authorizationManage.form.collection')"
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
