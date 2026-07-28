declare namespace Api {
  /**
   * namespace ClientManage
   *
   * backend api module: "/manage/clients"
   */
  namespace ClientManage {
    /** client */
    interface Client {
      id: number;
      name: string;
      status: string;
    }

    /** create client params */
    type ClientEditParams = CommonType.RecordNullable<{
      name: string;
      description: string;
    }>;
  }
}
