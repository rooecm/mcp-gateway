<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { FormInst, SelectOption } from 'naive-ui';
import { fetchCreateTool, fetchUpdateTool } from '@/service/api';
import { $t } from '@/locales';

defineOptions({ name: 'ToolOperateDrawer' });

interface Props {
  operateType: NaiveUI.TableOperateType;
  rowData?: Api.ToolManage.Tool | null;
  collectionOptions: Api.CollectionManage.CollectionOption[];
}

const props = defineProps<Props>();

interface Emits {
  (e: 'submitted'): void;
}

const emit = defineEmits<Emits>();

const visible = defineModel<boolean>('visible', { default: false });

const formRef = ref<FormInst | null>(null);
const submitLoading = ref(false);

const title = computed(() => (props.operateType === 'add' ? $t('common.add') : $t('common.edit')));

/** the edit model, status is an extra field beyond ToolEditParams for status toggling */
type Model = Api.ToolManage.ToolEditParams & { status?: Api.ToolManage.ToolStatus | null };

const model = ref<Model>(createDefaultModel());

function createDefaultModel(): Model {
  return {
    name: null,
    displayName: null,
    description: null,
    protocol: 'HTTP',
    status: 'ACTIVE',
    collectionIds: [],
    timeoutMs: 30000,
    retryCount: 0,
    circuitBreakerEnabled: false,
    endpoint: null,
    httpMethod: null,
    backendAuthType: null,
    backendAuthConfig: null,
    transport: null,
    upstreamToolName: null,
    paramMappings: null
  };
}

const protocolOptions = computed<SelectOption[]>(() => [
  { label: $t('page.toolManage.protocolType.http'), value: 'HTTP' },
  { label: $t('page.toolManage.protocolType.mcpNative'), value: 'MCP_NATIVE' }
]);

const statusOptions = computed<SelectOption[]>(() => [
  { label: $t('page.toolManage.statusType.active'), value: 'ACTIVE' },
  { label: $t('page.toolManage.statusType.inactive'), value: 'INACTIVE' }
]);

const httpMethodOptions: SelectOption[] = ['GET', 'POST', 'PUT', 'DELETE', 'PATCH'].map(item => ({
  label: item,
  value: item
}));

const transportOptions: SelectOption[] = ['SSE', 'STREAMABLE_HTTP', 'STDIO'].map(item => ({
  label: item,
  value: item
}));

const collectionSelectOptions = computed<SelectOption[]>(() =>
  props.collectionOptions.map(item => ({ label: item.name, value: item.id }))
);

/** NSwitch does not accept null, proxy the nullable model field as a boolean */
const circuitBreakerEnabled = computed({
  get: () => Boolean(model.value.circuitBreakerEnabled),
  set: (value: boolean) => {
    model.value.circuitBreakerEnabled = value;
  }
});

type RuleKey = 'name' | 'protocol' | 'status' | 'timeoutMs' | 'retryCount' | 'endpoint' | 'httpMethod';

const rules = computed<Partial<Record<RuleKey, App.Global.FormRule>>>(() => {
  const result: Partial<Record<RuleKey, App.Global.FormRule>> = {
    name: { required: true, message: $t('page.toolManage.form.name'), trigger: ['blur', 'input'] },
    protocol: { required: true, message: $t('page.toolManage.form.protocol'), trigger: ['blur', 'change'] },
    status: { required: true, message: $t('page.toolManage.form.status'), trigger: ['blur', 'change'] },
    timeoutMs: {
      type: 'number',
      required: true,
      message: $t('page.toolManage.form.timeoutMs'),
      trigger: ['blur', 'change']
    },
    retryCount: {
      type: 'number',
      required: true,
      message: $t('page.toolManage.form.retryCount'),
      trigger: ['blur', 'change']
    }
  };

  if (model.value.protocol === 'HTTP') {
    result.endpoint = { required: true, message: $t('page.toolManage.form.endpoint'), trigger: ['blur', 'input'] };
    result.httpMethod = { required: true, message: $t('page.toolManage.form.httpMethod'), trigger: ['blur', 'change'] };
  }

  return result;
});

/** clear the extension fields of the other protocol when protocol changes */
function handleProtocolChange(value: string | number | (string | number)[] | null) {
  if (value === 'HTTP') {
    model.value.transport = null;
    model.value.upstreamToolName = null;
  } else if (value === 'MCP_NATIVE') {
    model.value.endpoint = null;
    model.value.httpMethod = null;
    model.value.backendAuthType = null;
    model.value.backendAuthConfig = null;
  }
}

function handleInitModel() {
  if (props.operateType === 'edit' && props.rowData) {
    const { collectionIds, name, displayName, description, protocol, status, timeoutMs, retryCount } = props.rowData;
    const { circuitBreakerEnabled, endpoint, httpMethod, backendAuthType, transport, upstreamToolName, paramMappings } =
      props.rowData;

    model.value = {
      collectionIds,
      name,
      displayName,
      description,
      protocol,
      status,
      timeoutMs,
      retryCount,
      circuitBreakerEnabled,
      endpoint,
      httpMethod,
      backendAuthType,
      backendAuthConfig: null,
      transport,
      upstreamToolName,
      paramMappings
    };
    return;
  }

  model.value = createDefaultModel();
}

watch(visible, () => {
  if (visible.value) {
    handleInitModel();
    formRef.value?.restoreValidation();
  }
});

async function handleSubmit() {
  await formRef.value?.validate();

  submitLoading.value = true;
  try {
    const { error } =
      props.operateType === 'add'
        ? await fetchCreateTool(model.value)
        : await fetchUpdateTool(props.rowData!.id, model.value);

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
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="110">
        <NFormItem :label="$t('page.toolManage.name')" path="name">
          <NInput v-model:value="model.name" :placeholder="$t('page.toolManage.form.name')" />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.displayName')" path="displayName">
          <NInput v-model:value="model.displayName" :placeholder="$t('page.toolManage.form.displayName')" />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.description')" path="description">
          <NInput
            v-model:value="model.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="$t('page.toolManage.form.description')"
          />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.protocol')" path="protocol">
          <NSelect
            v-model:value="model.protocol"
            :options="protocolOptions"
            :placeholder="$t('page.toolManage.form.protocol')"
            @update:value="handleProtocolChange"
          />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.status')" path="status">
          <NSelect
            v-model:value="model.status"
            :options="statusOptions"
            :placeholder="$t('page.toolManage.form.status')"
          />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.collections')" path="collectionIds">
          <NSelect
            v-model:value="model.collectionIds"
            multiple
            :options="collectionSelectOptions"
            :placeholder="$t('page.toolManage.form.collections')"
          />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.timeoutMs')" path="timeoutMs">
          <NInputNumber
            v-model:value="model.timeoutMs"
            :min="1"
            class="w-full"
            :placeholder="$t('page.toolManage.form.timeoutMs')"
          />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.retryCount')" path="retryCount">
          <NInputNumber
            v-model:value="model.retryCount"
            :min="0"
            class="w-full"
            :placeholder="$t('page.toolManage.form.retryCount')"
          />
        </NFormItem>
        <NFormItem :label="$t('page.toolManage.circuitBreakerEnabled')" path="circuitBreakerEnabled">
          <NSwitch v-model:value="circuitBreakerEnabled" />
        </NFormItem>
        <template v-if="model.protocol === 'HTTP'">
          <NFormItem :label="$t('page.toolManage.endpoint')" path="endpoint">
            <NInput v-model:value="model.endpoint" :placeholder="$t('page.toolManage.form.endpoint')" />
          </NFormItem>
          <NFormItem :label="$t('page.toolManage.httpMethod')" path="httpMethod">
            <NSelect
              v-model:value="model.httpMethod"
              :options="httpMethodOptions"
              :placeholder="$t('page.toolManage.form.httpMethod')"
            />
          </NFormItem>
          <NFormItem :label="$t('page.toolManage.backendAuthType')" path="backendAuthType">
            <NInput v-model:value="model.backendAuthType" :placeholder="$t('page.toolManage.form.backendAuthType')" />
          </NFormItem>
          <NFormItem :label="$t('page.toolManage.backendAuthConfig')" path="backendAuthConfig">
            <NInput
              v-model:value="model.backendAuthConfig"
              type="textarea"
              :autosize="{ minRows: 2, maxRows: 4 }"
              :placeholder="$t('page.toolManage.form.backendAuthConfig')"
            />
          </NFormItem>
        </template>
        <template v-if="model.protocol === 'MCP_NATIVE'">
          <NFormItem :label="$t('page.toolManage.transport')" path="transport">
            <NSelect
              v-model:value="model.transport"
              :options="transportOptions"
              :placeholder="$t('page.toolManage.form.transport')"
            />
          </NFormItem>
          <NFormItem :label="$t('page.toolManage.upstreamToolName')" path="upstreamToolName">
            <NInput v-model:value="model.upstreamToolName" :placeholder="$t('page.toolManage.form.upstreamToolName')" />
          </NFormItem>
        </template>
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
