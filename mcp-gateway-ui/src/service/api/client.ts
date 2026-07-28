import { request } from '../request';

/** 获取全量客户端列表 */
export function fetchGetAllClients() {
  return request<Api.ClientManage.Client[]>({
    url: '/manage/clients',
    method: 'get'
  });
}

/** 新增客户端 */
export function fetchCreateClient(data: Api.ClientManage.ClientEditParams) {
  return request<Api.ClientManage.Client>({
    url: '/manage/clients',
    method: 'post',
    data
  });
}
