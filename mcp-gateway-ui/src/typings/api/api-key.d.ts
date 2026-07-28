declare namespace Api {
  /**
   * namespace ApiKeyManage
   *
   * backend api module: "/manage/api-keys"
   */
  namespace ApiKeyManage {
    /** api key status */
    type ApiKeyStatus = 'ACTIVE' | 'REVOKED';

    /** api key search params */
    interface ApiKeySearchParams extends CommonType.RecordNullable<Api.Common.CommonSearchParams> {
      status?: ApiKeyStatus | null;
    }

    /** api key */
    interface ApiKey {
      id: number;
      clientId: number;
      keyPrefix: string;
      name: string;
      status: ApiKeyStatus;
      expiresAt: string | null;
      createdAt: string;
      /** raw key, only returned once on creation, null otherwise */
      rawKey: string | null;
    }

    /** api key list */
    type ApiKeyList = Api.Common.PaginatingQueryRecord<ApiKey>;

    /** create/update api key params */
    type ApiKeyEditParams = CommonType.RecordNullable<Pick<ApiKey, 'clientId' | 'name' | 'expiresAt'>>;

    /** api key option for select dropdown */
    type ApiKeyOption = Pick<ApiKey, 'id' | 'name'>;
  }
}
