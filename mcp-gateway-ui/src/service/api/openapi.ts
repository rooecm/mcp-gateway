import { request } from '../request';

/** 导入 OpenAPI 规范并生成工具 */
export function fetchImportOpenApi(data: Api.OpenApi.OpenApiImportParams) {
  return request<Api.OpenApi.OpenApiImportResult>({
    url: '/manage/openapi/import',
    method: 'post',
    data
  });
}
