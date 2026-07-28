declare namespace Api {
  /**
   * namespace CollectionManage
   *
   * backend api module: "/manage/collections"
   */
  namespace CollectionManage {
    /** collection status */
    type CollectionStatus = 'ACTIVE' | 'INACTIVE';

    /** collection search params */
    interface CollectionSearchParams extends CommonType.RecordNullable<Api.Common.CommonSearchParams> {
      name?: string | null;
      namespace?: string | null;
      status?: CollectionStatus | null;
    }

    /** collection */
    interface Collection {
      id: number;
      name: string;
      description: string | null;
      namespace: string;
      status: CollectionStatus;
      createdAt: string;
      updatedAt: string | null;
    }

    /** collection list */
    type CollectionList = Api.Common.PaginatingQueryRecord<Collection>;

    /** create/update collection params */
    type CollectionEditParams = CommonType.RecordNullable<Pick<Collection, 'name' | 'description' | 'namespace' | 'status'>>;

    /** collection option for select dropdown */
    type CollectionOption = Pick<Collection, 'id' | 'name'>;

    /** tool item under a collection */
    interface CollectionTool {
      id: number;
      name: string;
      displayName: string | null;
      description: string | null;
      protocol: Api.ToolManage.ToolProtocol;
      status: Api.ToolManage.ToolStatus;
    }
  }
}
