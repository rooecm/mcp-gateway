<script setup lang="tsx">
import { computed, ref } from 'vue';
import type { DataTableColumns, FormInst, SelectOption } from 'naive-ui';
import { NTag } from 'naive-ui';
import { fetchGetAllCollections, fetchImportOpenApi } from '@/service/api';
import { $t } from '@/locales';

type ImportType = 'content' | 'url';

const importType = ref<ImportType>('content');

const formRef = ref<FormInst | null>(null);
const importLoading = ref(false);

const model = ref<Api.OpenApi.OpenApiImportParams>(createDefaultModel());

function createDefaultModel(): Api.OpenApi.OpenApiImportParams {
  return {
    specContent: null,
    specUrl: null,
    collectionId: null,
    namespace: null
  };
}

const collectionOptions = ref<Api.CollectionManage.CollectionOption[]>([]);

const collectionSelectOptions = computed<SelectOption[]>(() =>
  collectionOptions.value.map(item => ({ label: item.name, value: item.id }))
);

async function getCollectionOptions() {
  const { error, data } = await fetchGetAllCollections();
  if (!error) {
    collectionOptions.value = data;
  }
}

getCollectionOptions();

type RuleKey = 'specContent' | 'specUrl' | 'collectionId';

const rules = computed<Partial<Record<RuleKey, App.Global.FormRule>>>(() => {
  const result: Partial<Record<RuleKey, App.Global.FormRule>> = {
    collectionId: {
      type: 'number',
      required: true,
      message: $t('page.openapiImport.form.collection'),
      trigger: ['blur', 'change']
    }
  };

  if (importType.value === 'content') {
    result.specContent = {
      required: true,
      message: $t('page.openapiImport.form.specContent'),
      trigger: ['blur', 'input']
    };
  } else {
    result.specUrl = { required: true, message: $t('page.openapiImport.form.specUrl'), trigger: ['blur', 'input'] };
  }

  return result;
});

/** clear the field of the other import type when import type changes */
function handleImportTypeChange(value: string | number | boolean) {
  if (value === 'content') {
    model.value.specUrl = null;
  } else {
    model.value.specContent = null;
  }
  formRef.value?.restoreValidation();
}

const importResult = ref<Api.OpenApi.OpenApiImportResult | null>(null);

const resultColumns = computed<DataTableColumns<Api.ToolManage.Tool>>(() => [
  { key: 'name', title: $t('page.toolManage.name'), align: 'center', minWidth: 140 },
  { key: 'displayName', title: $t('page.toolManage.displayName'), align: 'center', minWidth: 120 },
  {
    key: 'protocol',
    title: $t('page.toolManage.protocol'),
    align: 'center',
    width: 110,
    render: row => (
      <NTag type={row.protocol === 'HTTP' ? 'info' : 'warning'} size="small">
        {row.protocol === 'HTTP' ? $t('page.toolManage.protocolType.http') : $t('page.toolManage.protocolType.mcpNative')}
      </NTag>
    )
  },
  { key: 'endpoint', title: $t('page.toolManage.endpoint'), align: 'center', minWidth: 200 }
]);

async function handleImport() {
  await formRef.value?.validate();

  importLoading.value = true;
  try {
    const params: Api.OpenApi.OpenApiImportParams = {
      specContent: importType.value === 'content' ? model.value.specContent : null,
      specUrl: importType.value === 'url' ? model.value.specUrl : null,
      collectionId: model.value.collectionId,
      namespace: model.value.namespace
    };

    const { error, data } = await fetchImportOpenApi(params);
    if (!error) {
      importResult.value = data;
      window.$message?.success($t('page.openapiImport.importSuccess', { count: data.length }));
    }
  } finally {
    importLoading.value = false;
  }
}
</script>

<template>
  <div class="min-h-500px flex-col-stretch gap-16px overflow-hidden lt-sm:overflow-auto">
    <NCard :title="$t('page.openapiImport.title')" :bordered="false" size="small" class="card-wrapper">
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="left" :label-width="120">
        <NFormItem :label="$t('page.openapiImport.importType')">
          <NRadioGroup v-model:value="importType" @update:value="handleImportTypeChange">
            <NRadio value="content">{{ $t('page.openapiImport.byContent') }}</NRadio>
            <NRadio value="url">{{ $t('page.openapiImport.byUrl') }}</NRadio>
          </NRadioGroup>
        </NFormItem>
        <NFormItem
          v-if="importType === 'content'"
          :label="$t('page.openapiImport.specContent')"
          path="specContent"
        >
          <NInput
            v-model:value="model.specContent"
            type="textarea"
            :autosize="{ minRows: 10, maxRows: 20 }"
            :placeholder="$t('page.openapiImport.form.specContent')"
          />
        </NFormItem>
        <NFormItem v-else :label="$t('page.openapiImport.specUrl')" path="specUrl">
          <NInput v-model:value="model.specUrl" :placeholder="$t('page.openapiImport.form.specUrl')" clearable />
        </NFormItem>
        <NFormItem :label="$t('page.openapiImport.collection')" path="collectionId">
          <NSelect
            v-model:value="model.collectionId"
            :options="collectionSelectOptions"
            :placeholder="$t('page.openapiImport.form.collection')"
            clearable
          />
        </NFormItem>
        <NFormItem :label="$t('page.openapiImport.namespace')" path="namespace">
          <NInput v-model:value="model.namespace" :placeholder="$t('page.openapiImport.form.namespace')" clearable />
        </NFormItem>
        <NFormItem :show-label="false">
          <NButton type="primary" :loading="importLoading" @click="handleImport">
            <template #icon>
              <SvgIcon icon="mdi:file-import-outline" />
            </template>
            {{ $t('page.openapiImport.import') }}
          </NButton>
        </NFormItem>
      </NForm>
    </NCard>
    <NCard
      v-if="importResult"
      :title="$t('page.openapiImport.importResult')"
      :bordered="false"
      size="small"
      class="card-wrapper"
    >
      <NAlert type="success" class="mb-16px">
        {{ $t('page.openapiImport.importSuccess', { count: importResult.length }) }}
      </NAlert>
      <NDataTable
        :columns="resultColumns"
        :data="importResult"
        size="small"
        :pagination="false"
        :row-key="row => row.id"
        :scroll-x="570"
      />
    </NCard>
  </div>
</template>

<style scoped></style>
