declare namespace Api {
  /**
   * namespace ToolManage
   *
   * backend api module: "/manage/tools"
   */
  namespace ToolManage {
    /** tool protocol */
    type ToolProtocol = 'HTTP' | 'MCP_NATIVE';

    /** tool status */
    type ToolStatus = 'ACTIVE' | 'INACTIVE';

    /** tool search params */
    interface ToolSearchParams extends CommonType.RecordNullable<Api.Common.CommonSearchParams> {
      name?: string | null;
      protocol?: ToolProtocol | null;
      status?: ToolStatus | null;
    }

    /** tool param mapping */
    interface ParamMapping {
      /** param name exposed to MCP client */
      mcpParamName: string;
      /** param name of the backend api */
      backendParamName: string;
      paramType: string;
      paramDescription: string | null;
      /** JSON string of param constraints */
      paramConstraints: string | null;
      /** param location: path / query / header / body */
      paramLocation: string;
      required: boolean;
      defaultValue: string | null;
    }

    /** tool */
    interface Tool {
      id: number;
      collectionIds: number[];
      name: string;
      displayName: string | null;
      description: string | null;
      protocol: ToolProtocol;
      status: ToolStatus;
      timeoutMs: number;
      retryCount: number;
      circuitBreakerEnabled: boolean;
      /** HTTP extension field (filled when protocol = HTTP) */
      endpoint: string | null;
      /** HTTP extension field (filled when protocol = HTTP) */
      httpMethod: string | null;
      /** HTTP extension field (filled when protocol = HTTP) */
      backendAuthType: string | null;
      /** MCP_NATIVE extension field (filled when protocol = MCP_NATIVE) */
      transport: string | null;
      /** MCP_NATIVE extension field (filled when protocol = MCP_NATIVE) */
      upstreamToolName: string | null;
      paramMappings: ParamMapping[] | null;
      createdAt: string;
      updatedAt: string | null;
    }

    /** tool list */
    type ToolList = Api.Common.PaginatingQueryRecord<Tool>;

    /** create/update tool params */
    type ToolEditParams = CommonType.RecordNullable<
      Pick<
        Tool,
        | 'collectionIds'
        | 'name'
        | 'displayName'
        | 'description'
        | 'protocol'
        | 'timeoutMs'
        | 'retryCount'
        | 'circuitBreakerEnabled'
        | 'endpoint'
        | 'httpMethod'
        | 'backendAuthType'
        | 'transport'
        | 'upstreamToolName'
        | 'paramMappings'
      > & {
        /** backend auth config in plaintext, encrypted at server side */
        backendAuthConfig: string;
      }
    >;
  }
}
