import { request } from '../request';

/** 获取仪表盘统计数据 */
export function fetchGetDashboardStats() {
  return request<Api.Dashboard.DashboardStats>({
    url: '/manage/dashboard/stats',
    method: 'get'
  });
}
