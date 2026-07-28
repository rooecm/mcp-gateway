<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { FormInst, FormItemRule } from 'naive-ui';
import { fetchCreateApiKey, fetchCreateClient, fetchUpdateApiKey } from '@/service/api';
import { $t } from '@/locales';

defineOptions({ name: 'ApiKeyOperateDrawer' });

interface Props {
  /** the type of operation */
  operateType: NaiveUI.TableOperateType;
  /** the edit row data */
  rowData?: Api.ApiKeyManage.ApiKey | null;
  /** client options for select */
  clients: Api.ClientManage.Client[];
}

const props = defineProps<Props>();

interface Emits {
  (e: 'submitted'): void;
  (e: 'clientCreated'): void;
}

const emit = defineEmits<Emits>();

const visible = defineModel<boolean>('visible', { default: false });

const formRef = ref<HTMLElement & FormInst>();
const submitLoading = ref(false);

const title = computed(() => (props.operateType === 'add' ? $t('common.add') : $t('common.edit')));

const clientOptions = computed<CommonType.Option<number>[]>(() =>
  props.clients.map(item => ({ value: item.id, label: item.name }))
);

const model = ref<Api.ApiKeyManage.ApiKeyEditParams>(createDefaultModel());

function createDefaultModel(): Api.ApiKeyManage.ApiKeyEditParams {
  return {
    clientId: null,
    name: null,
    expiresAt: null
  };
}

const rules = computed<Record<string, FormItemRule | FormItemRule[]>>(() => ({
  clientId: { type: 'number', required: true, message: $t('page.apiKeyManage.form.client'), trigger: ['blur', 'change'] },
  name: { required: true, message: $t('page.apiKeyManage.form.name'), trigger: ['blur', 'input'] }
}));

watch(visible, () => {
  if (visible.value) {
    if (props.operateType === 'edit' && props.rowData) {
      const { clientId, name, expiresAt } = props.rowData;
      model.value = { clientId, name, expiresAt };
    } else {
      model.value = createDefaultModel();
    }
  }
});

// raw key modal: shown once after creation
const rawKey = ref('');
const rawKeyModalVisible = ref(false);

async function handleCopyRawKey() {
  try {
    await navigator.clipboard.writeText(rawKey.value);
    window.$message?.success($t('page.apiKeyManage.copySuccess'));
  } catch {
    window.$message?.error($t('common.error'));
  }
}

// create client modal
const clientModalVisible = ref(false);
const clientFormRef = ref<HTMLElement & FormInst>();
const clientSubmitLoading = ref(false);

const clientModel = ref<Api.ClientManage.ClientEditParams>(createDefaultClientModel());

function createDefaultClientModel(): Api.ClientManage.ClientEditParams {
  return {
    name: null,
    description: null
  };
}

const clientRules = computed<Record<string, FormItemRule | FormItemRule[]>>(() => ({
  name: { required: true, message: $t('page.apiKeyManage.form.clientName'), trigger: ['blur', 'input'] }
}));

function openClientModal() {
  clientModel.value = createDefaultClientModel();
  clientModalVisible.value = true;
}

async function handleCreateClient() {
  await clientFormRef.value?.validate();
  clientSubmitLoading.value = true;
  try {
    const { error, data } = await fetchCreateClient(clientModel.value);
    if (!error) {
      window.$message?.success($t('common.addSuccess'));
      model.value.clientId = data.id;
      clientModalVisible.value = false;
      emit('clientCreated');
    }
  } finally {
    clientSubmitLoading.value = false;
  }
}

async function handleSubmit() {
  await formRef.value?.validate();
  submitLoading.value = true;
  try {
    if (props.operateType === 'add') {
      const { error, data } = await fetchCreateApiKey(model.value);
      if (!error) {
        window.$message?.success($t('common.addSuccess'));
        visible.value = false;
        emit('submitted');
        if (data.rawKey) {
          rawKey.value = data.rawKey;
          rawKeyModalVisible.value = true;
        }
      }
    } else {
      const { error } = await fetchUpdateApiKey(props.rowData!.id, model.value);
      if (!error) {
        window.$message?.success($t('common.updateSuccess'));
        visible.value = false;
        emit('submitted');
      }
    }
  } finally {
    submitLoading.value = false;
  }
}
</script>

<template>
  <div>
    <NDrawer v-model:show="visible" display-directive="show" :width="400">
      <NDrawerContent :title="title" :native-scrollbar="false" closable>
        <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="100">
          <NFormItem :label="$t('page.apiKeyManage.client')" path="clientId">
            <div class="w-full flex-y-center gap-8px">
              <NSelect
                v-model:value="model.clientId"
                :options="clientOptions"
                :placeholder="$t('page.apiKeyManage.form.client')"
                clearable
                class="flex-1"
              />
              <NButton size="small" ghost type="primary" @click="openClientModal">
                {{ $t('page.apiKeyManage.createClient') }}
              </NButton>
            </div>
          </NFormItem>
          <NFormItem :label="$t('page.apiKeyManage.name')" path="name">
            <NInput v-model:value="model.name" :placeholder="$t('page.apiKeyManage.form.name')" clearable />
          </NFormItem>
          <NFormItem :label="$t('page.apiKeyManage.expiresAt')" path="expiresAt">
            <NDatePicker
              v-model:formatted-value="model.expiresAt"
              type="datetime"
              value-format="yyyy-MM-dd'T'HH:mm:ss"
              :placeholder="$t('page.apiKeyManage.form.expiresAt')"
              clearable
              class="w-full"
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
    <NModal
      v-model:show="clientModalVisible"
      preset="card"
      :title="$t('page.apiKeyManage.createClient')"
      class="w-480px"
    >
      <NForm ref="clientFormRef" :model="clientModel" :rules="clientRules" label-placement="left" :label-width="100">
        <NFormItem :label="$t('page.apiKeyManage.clientName')" path="name">
          <NInput v-model:value="clientModel.name" :placeholder="$t('page.apiKeyManage.form.clientName')" clearable />
        </NFormItem>
        <NFormItem :label="$t('page.apiKeyManage.clientDescription')" path="description">
          <NInput
            v-model:value="clientModel.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="$t('page.apiKeyManage.clientDescription')"
          />
        </NFormItem>
      </NForm>
      <template #footer>
        <NSpace justify="end" :size="16">
          <NButton @click="clientModalVisible = false">{{ $t('common.cancel') }}</NButton>
          <NButton type="primary" :loading="clientSubmitLoading" @click="handleCreateClient">
            {{ $t('common.confirm') }}
          </NButton>
        </NSpace>
      </template>
    </NModal>
    <NModal
      v-model:show="rawKeyModalVisible"
      preset="card"
      :title="$t('page.apiKeyManage.rawKey')"
      :mask-closable="false"
      :close-on-esc="false"
      class="w-560px"
    >
      <NSpace vertical :size="16">
        <NAlert type="warning" :title="$t('common.warning')">
          {{ $t('page.apiKeyManage.rawKeyTip') }}
        </NAlert>
        <NInputGroup>
          <NInput :value="rawKey" readonly />
          <NButton type="primary" @click="handleCopyRawKey">
            {{ $t('page.apiKeyManage.copyRawKey') }}
          </NButton>
        </NInputGroup>
      </NSpace>
      <template #footer>
        <NSpace justify="end">
          <NButton @click="rawKeyModalVisible = false">{{ $t('common.close') }}</NButton>
        </NSpace>
      </template>
    </NModal>
  </div>
</template>

<style scoped></style>
