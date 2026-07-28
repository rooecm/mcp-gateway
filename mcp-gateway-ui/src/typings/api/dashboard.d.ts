declare namespace Api {
  /**
   * namespace Dashboard
   *
   * backend api module: "/manage/dashboard"
   */
  namespace Dashboard {
    /** dashboard stats */
    interface DashboardStats {
      toolCount: number;
      collectionCount: number;
      apiKeyCount: number;
      clientCount: number;
    }
  }
}
