import { request } from '../request';

/** 获取授权分页列表 */
export function fetchGetAuthorizationList(params?: Api.AuthorizationManage.AuthorizationSearchParams) {
  return request<Api.AuthorizationManage.AuthorizationList>({
    url: '/manage/authorizations',
    method: 'get',
    params
  });
}

/** 新增授权 */
export function fetchCreateAuthorization(data: Api.AuthorizationManage.AuthorizationEditParams) {
  return request<Api.AuthorizationManage.Authorization>({
    url: '/manage/authorizations',
    method: 'post',
    data
  });
}

/** 删除授权 */
export function fetchDeleteAuthorization(id: number) {
  return request<null>({
    url: `/manage/authorizations/${id}`,
    method: 'delete'
  });
}
