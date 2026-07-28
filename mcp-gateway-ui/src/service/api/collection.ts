import { request } from '../request';

/** 获取集合分页列表 */
export function fetchGetCollectionList(params?: Api.CollectionManage.CollectionSearchParams) {
  return request<Api.CollectionManage.CollectionList>({
    url: '/manage/collections',
    method: 'get',
    params
  });
}

/** 获取全量集合下拉选项 */
export function fetchGetAllCollections() {
  return request<Api.CollectionManage.CollectionOption[]>({
    url: '/manage/collections/all',
    method: 'get'
  });
}

/** 获取集合下关联的工具列表 */
export function fetchGetCollectionTools(id: number) {
  return request<Api.CollectionManage.CollectionTool[]>({
    url: `/manage/collections/${id}/tools`,
    method: 'get'
  });
}

/** 新增集合 */
export function fetchCreateCollection(data: Api.CollectionManage.CollectionEditParams) {
  return request<Api.CollectionManage.Collection>({
    url: '/manage/collections',
    method: 'post',
    data
  });
}

/** 更新集合 */
export function fetchUpdateCollection(id: number, data: Api.CollectionManage.CollectionEditParams) {
  return request<Api.CollectionManage.Collection>({
    url: `/manage/collections/${id}`,
    method: 'put',
    data
  });
}

/** 删除集合 */
export function fetchDeleteCollection(id: number) {
  return request<null>({
    url: `/manage/collections/${id}`,
    method: 'delete'
  });
}
