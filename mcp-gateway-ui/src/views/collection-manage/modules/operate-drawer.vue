<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { FormInst } from 'naive-ui';
import { fetchCreateCollection, fetchUpdateCollection } from '@/service/api';
import { $t } from '@/locales';

defineOptions({ name: 'CollectionOperateDrawer' });

interface Props {
  operateType: NaiveUI.TableOperateType;
  rowData?: Api.CollectionManage.Collection | null;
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

const model = ref<Api.CollectionManage.CollectionEditParams>(createDefaultModel());

function createDefaultModel(): Api.CollectionManage.CollectionEditParams {
  return {
    name: null,
    namespace: null,
    description: null
  };
}

type RuleKey = 'name' | 'namespace';

const rules = computed<Record<RuleKey, App.Global.FormRule>>(() => ({
  name: { required: true, message: $t('page.collectionManage.form.name'), trigger: ['blur', 'input'] },
  namespace: { required: true, message: $t('page.collectionManage.form.namespace'), trigger: ['blur', 'input'] }
}));

function handleInitModel() {
  if (props.operateType === 'edit' && props.rowData) {
    const { name, namespace, description } = props.rowData;
    model.value = { name, namespace, description };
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
        ? await fetchCreateCollection(model.value)
        : await fetchUpdateCollection(props.rowData!.id, model.value);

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
  <NDrawer v-model:show="visible" display-directive="show" :width="360">
    <NDrawerContent :title="title" :native-scrollbar="false" closable>
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="90">
        <NFormItem :label="$t('page.collectionManage.name')" path="name">
          <NInput v-model:value="model.name" :placeholder="$t('page.collectionManage.form.name')" />
        </NFormItem>
        <NFormItem :label="$t('page.collectionManage.namespace')" path="namespace">
          <NInput v-model:value="model.namespace" :placeholder="$t('page.collectionManage.form.namespace')" />
        </NFormItem>
        <NFormItem :label="$t('page.collectionManage.description')" path="description">
          <NInput
            v-model:value="model.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="$t('page.collectionManage.form.description')"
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
