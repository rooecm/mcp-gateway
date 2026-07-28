declare namespace Api {
  /**
   * namespace OpenApi
   *
   * backend api module: "/manage/openapi"
   */
  namespace OpenApi {
    /** openapi import params */
    type OpenApiImportParams = CommonType.RecordNullable<{
      /** OpenAPI spec content (JSON/YAML) */
      specContent: string;
      /** or the url of the OpenAPI spec */
      specUrl: string;
      /** target collection id */
      collectionId: number;
      /** namespace of imported tools */
      namespace: string;
    }>;

    /** openapi import result: the imported tools */
    type OpenApiImportResult = Api.ToolManage.Tool[];
  }
}
