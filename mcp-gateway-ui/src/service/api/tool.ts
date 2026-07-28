import { request } from '../request';

/** 获取工具分页列表 */
export function fetchGetToolList(params?: Api.ToolManage.ToolSearchParams) {
  return request<Api.ToolManage.ToolList>({
    url: '/manage/tools',
    method: 'get',
    params
  });
}

/** 新增工具 */
export function fetchCreateTool(data: Api.ToolManage.ToolEditParams) {
  return request<Api.ToolManage.Tool>({
    url: '/manage/tools',
    method: 'post',
    data
  });
}

/** 更新工具 */
export function fetchUpdateTool(id: number, data: Api.ToolManage.ToolEditParams) {
  return request<Api.ToolManage.Tool>({
    url: `/manage/tools/${id}`,
    method: 'put',
    data
  });
}

/** 删除工具 */
export function fetchDeleteTool(id: number) {
  return request<null>({
    url: `/manage/tools/${id}`,
    method: 'delete'
  });
}
