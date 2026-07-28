declare namespace Api {
  /**
   * namespace AuthorizationManage
   *
   * backend api module: "/manage/authorizations"
   */
  namespace AuthorizationManage {
    /** authorization search params */
    interface AuthorizationSearchParams extends CommonType.RecordNullable<Api.Common.CommonSearchParams> {
      clientId?: number | null;
      collectionId?: number | null;
    }

    /** authorization */
    interface Authorization {
      id: number;
      clientId: number;
      collectionId: number;
      grantedAt: string;
      grantedBy: string | null;
    }

    /** authorization list */
    type AuthorizationList = Api.Common.PaginatingQueryRecord<Authorization>;

    /** create authorization params */
    type AuthorizationEditParams = CommonType.RecordNullable<
      Pick<Authorization, 'clientId' | 'collectionId' | 'grantedBy'>
    >;
  }
}
