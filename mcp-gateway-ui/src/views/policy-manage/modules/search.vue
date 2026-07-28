<script setup lang="ts">
import { computed } from 'vue';
import { $t } from '@/locales';

defineOptions({ name: 'PolicySearch' });

interface Emits {
  (e: 'search'): void;
  (e: 'reset'): void;
}

const emit = defineEmits<Emits>();

const model = defineModel<Api.PolicyManage.PolicySearchParams>('model', { required: true });

const typeOptions = computed<CommonType.Option<Api.PolicyManage.PolicyType>[]>(() => [
  { value: 'RATE_LIMIT', label: $t('page.policyManage.typeOption.rateLimit') },
  { value: 'IP_WHITELIST', label: $t('page.policyManage.typeOption.ipWhitelist') },
  { value: 'TOOL_ACCESS', label: $t('page.policyManage.typeOption.toolAccess') },
  { value: 'TIME_WINDOW', label: $t('page.policyManage.typeOption.timeWindow') }
]);

const enabledOptions = computed<CommonType.Option<number>[]>(() => [
  { value: 1, label: $t('common.yesOrNo.yes') },
  { value: 0, label: $t('common.yesOrNo.no') }
]);

/** NSelect 不支持 boolean 值，用 1/0 代理 enabled 字段 */
const enabledValue = computed<number | null>({
  get: () => {
    if (model.value.enabled === null || model.value.enabled === undefined) {
      return null;
    }
    return model.value.enabled ? 1 : 0;
  },
  set: value => {
    model.value.enabled = value === null ? null : value === 1;
  }
});
</script>

<template>
  <NCard :bordered="false" size="small" class="card-wrapper">
    <NCollapse>
      <NCollapseItem :title="$t('common.search')" name="search">
        <NForm :model="model" label-placement="left" :label-width="80">
          <NGrid responsive="screen" item-responsive :x-gap="8" :y-gap="8">
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.policyManage.name')" path="name">
              <NInput v-model:value="model.name" :placeholder="$t('page.policyManage.form.name')" clearable />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.policyManage.type')" path="type">
              <NSelect
                v-model:value="model.type"
                :options="typeOptions"
                :placeholder="$t('page.policyManage.form.type')"
                clearable
              />
            </NFormItemGi>
            <NFormItemGi span="24 s:12 m:6" :label="$t('page.policyManage.enabled')" path="enabled">
              <NSelect
                v-model:value="enabledValue"
                :options="enabledOptions"
                :placeholder="$t('page.policyManage.enabled')"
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
