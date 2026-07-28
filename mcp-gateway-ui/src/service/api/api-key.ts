import { request } from '../request';

/** 获取 API Key 分页列表 */
export function fetchGetApiKeyList(params?: Api.ApiKeyManage.ApiKeySearchParams) {
  return request<Api.ApiKeyManage.ApiKeyList>({
    url: '/manage/api-keys',
    method: 'get',
    params
  });
}

/** 获取全量 API Key 下拉选项 */
export function fetchGetAllApiKeys() {
  return request<Api.ApiKeyManage.ApiKeyOption[]>({
    url: '/manage/api-keys/all',
    method: 'get'
  });
}

/** 新增 API Key（响应含 rawKey，仅创建时返回一次） */
export function fetchCreateApiKey(data: Api.ApiKeyManage.ApiKeyEditParams) {
  return request<Api.ApiKeyManage.ApiKey>({
    url: '/manage/api-keys',
    method: 'post',
    data
  });
}

/** 更新 API Key */
export function fetchUpdateApiKey(id: number, data: Api.ApiKeyManage.ApiKeyEditParams) {
  return request<Api.ApiKeyManage.ApiKey>({
    url: `/manage/api-keys/${id}`,
    method: 'put',
    data
  });
}

/** 删除 API Key */
export function fetchDeleteApiKey(id: number) {
  return request<null>({
    url: `/manage/api-keys/${id}`,
    method: 'delete'
  });
}

/** 吊销 API Key */
export function fetchRevokeApiKey(id: number) {
  return request<null>({
    url: `/manage/api-keys/${id}/revoke`,
    method: 'post'
  });
}
