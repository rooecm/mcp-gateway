import { request } from '../request';

/** 获取策略分页列表 */
export function fetchGetPolicyList(params?: Api.PolicyManage.PolicySearchParams) {
  return request<Api.PolicyManage.PolicyList>({
    url: '/manage/policies',
    method: 'get',
    params
  });
}

/** 新增策略 */
export function fetchCreatePolicy(data: Api.PolicyManage.PolicyEditParams) {
  return request<Api.PolicyManage.Policy>({
    url: '/manage/policies',
    method: 'post',
    data
  });
}

/** 更新策略 */
export function fetchUpdatePolicy(id: number, data: Api.PolicyManage.PolicyEditParams) {
  return request<Api.PolicyManage.Policy>({
    url: `/manage/policies/${id}`,
    method: 'put',
    data
  });
}

/** 删除策略 */
export function fetchDeletePolicy(id: number) {
  return request<null>({
    url: `/manage/policies/${id}`,
    method: 'delete'
  });
}
