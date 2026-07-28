<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { FormInst, FormItemRule } from 'naive-ui';
import { fetchCreatePolicy, fetchUpdatePolicy } from '@/service/api';
import { $t } from '@/locales';

defineOptions({ name: 'PolicyOperateDrawer' });

interface Props {
  /** the type of operation */
  operateType: NaiveUI.TableOperateType;
  /** the edit row data */
  rowData?: Api.PolicyManage.Policy | null;
  /** api key options for select */
  apiKeys: Api.ApiKeyManage.ApiKeyOption[];
}

const props = defineProps<Props>();

interface Emits {
  (e: 'submitted'): void;
}

const emit = defineEmits<Emits>();

const visible = defineModel<boolean>('visible', { default: false });

const formRef = ref<HTMLElement & FormInst>();
const submitLoading = ref(false);

const title = computed(() => (props.operateType === 'add' ? $t('common.add') : $t('common.edit')));

const apiKeyOptions = computed<CommonType.Option<number>[]>(() =>
  props.apiKeys.map(item => ({ value: item.id, label: item.name }))
);

const typeOptions = computed<CommonType.Option<Api.PolicyManage.PolicyType>[]>(() => [
  { value: 'RATE_LIMIT', label: $t('page.policyManage.typeOption.rateLimit') },
  { value: 'IP_WHITELIST', label: $t('page.policyManage.typeOption.ipWhitelist') },
  { value: 'TOOL_ACCESS', label: $t('page.policyManage.typeOption.toolAccess') },
  { value: 'TIME_WINDOW', label: $t('page.policyManage.typeOption.timeWindow') }
]);

/** 各策略类型的配置 JSON 示例（技术占位内容，无需翻译） */
const configPlaceholderMap: Record<Api.PolicyManage.PolicyType, string> = {
  RATE_LIMIT: '{"limit": 100, "windowSeconds": 60}',
  IP_WHITELIST: '{"ips": ["192.168.1.1", "10.0.0.0/8"]}',
  TOOL_ACCESS: '{"allowedTools": ["tool-a", "tool-b"]}',
  TIME_WINDOW: '{"start": "09:00", "end": "18:00", "timezone": "Asia/Shanghai"}'
};

const configPlaceholder = computed(() =>
  model.value.type ? configPlaceholderMap[model.value.type] : $t('page.policyManage.form.config')
);

const model = ref<Api.PolicyManage.PolicyEditParams>(createDefaultModel());

function createDefaultModel(): Api.PolicyManage.PolicyEditParams {
  return {
    apiKeyId: null,
    name: null,
    type: null,
    config: null,
    priority: 0,
    enabled: true
  };
}

/** NSwitch 不接受 null，用 boolean 代理 enabled 字段 */
const enabledValue = computed<boolean>({
  get: () => Boolean(model.value.enabled),
  set: value => {
    model.value.enabled = value;
  }
});

const rules = computed<Record<string, FormItemRule | FormItemRule[]>>(() => ({
  name: { required: true, message: $t('page.policyManage.form.name'), trigger: ['blur', 'input'] },
  type: { required: true, message: $t('page.policyManage.form.type'), trigger: ['blur', 'change'] },
  priority: {
    type: 'number',
    required: true,
    message: $t('page.policyManage.form.priority'),
    trigger: ['blur', 'change']
  },
  config: { required: true, message: $t('page.policyManage.form.config'), trigger: ['blur', 'input'] }
}));

watch(visible, () => {
  if (visible.value) {
    if (props.operateType === 'edit' && props.rowData) {
      const { apiKeyId, name, type, config, priority, enabled } = props.rowData;
      model.value = { apiKeyId, name, type, config, priority, enabled };
    } else {
      model.value = createDefaultModel();
    }
  }
});

function validateConfigJson() {
  try {
    JSON.parse(model.value.config || '');
    return true;
  } catch {
    window.$message?.error($t('page.policyManage.configInvalid'));
    return false;
  }
}

async function handleSubmit() {
  await formRef.value?.validate();
  if (!validateConfigJson()) {
    return;
  }
  submitLoading.value = true;
  try {
    const { error } =
      props.operateType === 'add'
        ? await fetchCreatePolicy(model.value)
        : await fetchUpdatePolicy(props.rowData!.id, model.value);
    if (!error) {
      window.$message?.success(props.operateType === 'add' ? $t('common.addSuccess') : $t('common.updateSuccess'));
      visible.value = false;
      emit('submitted');
    }
  } finally {
    submitLoading.value = false;
  }
}
</script>

<template>
  <NDrawer v-model:show="visible" display-directive="show" :width="480">
    <NDrawerContent :title="title" :native-scrollbar="false" closable>
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="100">
        <NFormItem :label="$t('page.policyManage.apiKey')" path="apiKeyId">
          <NSelect
            v-model:value="model.apiKeyId"
            :options="apiKeyOptions"
            :placeholder="$t('page.policyManage.form.apiKey')"
            clearable
          />
        </NFormItem>
        <NFormItem :label="$t('page.policyManage.name')" path="name">
          <NInput v-model:value="model.name" :placeholder="$t('page.policyManage.form.name')" clearable />
        </NFormItem>
        <NFormItem :label="$t('page.policyManage.type')" path="type">
          <NSelect v-model:value="model.type" :options="typeOptions" :placeholder="$t('page.policyManage.form.type')" />
        </NFormItem>
        <NFormItem :label="$t('page.policyManage.priority')" path="priority">
          <NInputNumber
            v-model:value="model.priority"
            :min="0"
            :placeholder="$t('page.policyManage.form.priority')"
            class="w-full"
          />
        </NFormItem>
        <NFormItem :label="$t('page.policyManage.enabled')" path="enabled">
          <NSwitch v-model:value="enabledValue" />
        </NFormItem>
        <NFormItem :label="$t('page.policyManage.config')" path="config">
          <NInput
            v-model:value="model.config"
            type="textarea"
            :autosize="{ minRows: 6, maxRows: 12 }"
            :placeholder="configPlaceholder"
          />
        </NFormItem>
      </NForm>
      <template #footer>
        <NSpace :size="16">
          <NButton @click="visible = false">{{ $t('common.cancel') }}</NButton>
          <NButton type="primary" :loading="submitLoading" @click="handleSubmit">
            {{ $t('common.confirm') }}
          </NButton>
        </NSpace>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<style scoped></style>
