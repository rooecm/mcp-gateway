<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { FormInst, FormItemRule } from 'naive-ui';
import { fetchCreateAuthorization } from '@/service/api';
import { $t } from '@/locales';

defineOptions({ name: 'AuthorizationOperateDrawer' });

interface Props {
  /** the type of operation (authorization only supports add) */
  operateType: NaiveUI.TableOperateType;
  /** client options for select */
  clients: Api.ClientManage.Client[];
  /** collection options for select */
  collections: Api.CollectionManage.CollectionOption[];
}

const props = defineProps<Props>();

interface Emits {
  (e: 'submitted'): void;
}

const emit = defineEmits<Emits>();

const visible = defineModel<boolean>('visible', { default: false });

const formRef = ref<HTMLElement & FormInst>();
const submitLoading = ref(false);

const title = computed(() => $t('common.add'));

const clientOptions = computed<CommonType.Option<number>[]>(() =>
  props.clients.map(item => ({ value: item.id, label: item.name }))
);

const collectionOptions = computed<CommonType.Option<number>[]>(() =>
  props.collections.map(item => ({ value: item.id, label: item.name }))
);

const model = ref<Api.AuthorizationManage.AuthorizationEditParams>(createDefaultModel());

function createDefaultModel(): Api.AuthorizationManage.AuthorizationEditParams {
  return {
    clientId: null,
    collectionId: null
  };
}

const rules = computed<Record<string, FormItemRule | FormItemRule[]>>(() => ({
  clientId: {
    type: 'number',
    required: true,
    message: $t('page.authorizationManage.form.client'),
    trigger: ['blur', 'change']
  },
  collectionId: {
    type: 'number',
    required: true,
    message: $t('page.authorizationManage.form.collection'),
    trigger: ['blur', 'change']
  }
}));

watch(visible, () => {
  if (visible.value) {
    model.value = createDefaultModel();
  }
});

async function handleSubmit() {
  await formRef.value?.validate();
  submitLoading.value = true;
  try {
    const { error } = await fetchCreateAuthorization(model.value);
    if (!error) {
      window.$message?.success($t('common.addSuccess'));
      visible.value = false;
      emit('submitted');
    }
  } finally {
    submitLoading.value = false;
  }
}
</script>

<template>
  <NDrawer v-model:show="visible" display-directive="show" :width="400">
    <NDrawerContent :title="title" :native-scrollbar="false" closable>
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="100">
        <NFormItem :label="$t('page.authorizationManage.client')" path="clientId">
          <NSelect
            v-model:value="model.clientId"
            :options="clientOptions"
            :placeholder="$t('page.authorizationManage.form.client')"
            clearable
          />
        </NFormItem>
        <NFormItem :label="$t('page.authorizationManage.collection')" path="collectionId">
          <NSelect
            v-model:value="model.collectionId"
            :options="collectionOptions"
            :placeholder="$t('page.authorizationManage.form.collection')"
            clearable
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
