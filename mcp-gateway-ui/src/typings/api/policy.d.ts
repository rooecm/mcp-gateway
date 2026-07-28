declare namespace Api {
  /**
   * namespace PolicyManage
   *
   * backend api module: "/manage/policies"
   */
  namespace PolicyManage {
    /** policy type */
    type PolicyType = 'RATE_LIMIT' | 'IP_WHITELIST' | 'TOOL_ACCESS' | 'TIME_WINDOW';

    /** policy search params */
    interface PolicySearchParams extends CommonType.RecordNullable<Api.Common.CommonSearchParams> {
      name?: string | null;
      type?: PolicyType | null;
      enabled?: boolean | null;
    }

    /** policy */
    interface Policy {
      id: number;
      /** related api key id, null means global policy */
      apiKeyId: number | null;
      name: string;
      type: PolicyType;
      /** policy config, JSON string */
      config: string;
      priority: number;
      enabled: boolean;
      createdAt: string;
    }

    /** policy list */
    type PolicyList = Api.Common.PaginatingQueryRecord<Policy>;

    /** create/update policy params */
    type PolicyEditParams = CommonType.RecordNullable<
      Pick<Policy, 'apiKeyId' | 'name' | 'type' | 'config' | 'priority' | 'enabled'>
    >;
  }
}
