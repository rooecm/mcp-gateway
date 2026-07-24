package com.mcpgateway.management.converter;

import com.mcpgateway.management.dto.ParamMappingDto;
import com.mcpgateway.management.dto.ToolCreateRequestDto;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Converts an OpenAPI 3.x specification (JSON or YAML) into a list of
 * {@link ToolCreateRequestDto} objects, one per HTTP operation.
 * <p>
 * This class performs <strong>synchronous</strong> parsing via swagger-parser
 * (a blocking library). Callers running on reactive event loops must offload
 * the invocation to {@code Schedulers.boundedElastic()}.
 */
@Component
public class OpenApiToToolConverter {

    private static final Logger log = LoggerFactory.getLogger(OpenApiToToolConverter.class);

    /**
     * Parses the given OpenAPI spec content and produces a list of tool
     * creation requests.
     *
     * @param specContent   the raw OpenAPI JSON/YAML string
     * @param collectionId  the target collection ID for all generated tools
     * @param namespace     the namespace prefix for tool names (defaults to
     *                      {@code "imported"} if null or blank)
     * @return a list of {@link ToolCreateRequestDto}, never {@code null}
     */
    public List<ToolCreateRequestDto> convert(String specContent, Long collectionId, String namespace) {
        String ns = (namespace == null || namespace.isBlank()) ? "imported" : namespace;

        SwaggerParseResult parseResult = new OpenAPIV3Parser().readContents(specContent);
        if (parseResult == null || parseResult.getOpenAPI() == null) {
            String messages = (parseResult != null && parseResult.getMessages() != null)
                    ? String.join("; ", parseResult.getMessages())
                    : "unknown parsing error";
            throw new IllegalArgumentException("Failed to parse OpenAPI spec: " + messages);
        }

        OpenAPI openAPI = parseResult.getOpenAPI();
        List<ToolCreateRequestDto> tools = new ArrayList<>();

        if (openAPI.getPaths() == null) {
            return tools;
        }

        for (Map.Entry<String, PathItem> entry : openAPI.getPaths().entrySet()) {
            String path = entry.getKey();
            PathItem pathItem = entry.getValue();
            if (pathItem == null) {
                continue;
            }

            if (pathItem.getGet() != null) {
                tools.add(createToolFromOperation(pathItem.getGet(), path, "GET", collectionId, ns, openAPI));
            }
            if (pathItem.getPost() != null) {
                tools.add(createToolFromOperation(pathItem.getPost(), path, "POST", collectionId, ns, openAPI));
            }
            if (pathItem.getPut() != null) {
                tools.add(createToolFromOperation(pathItem.getPut(), path, "PUT", collectionId, ns, openAPI));
            }
            if (pathItem.getDelete() != null) {
                tools.add(createToolFromOperation(pathItem.getDelete(), path, "DELETE", collectionId, ns, openAPI));
            }
            if (pathItem.getPatch() != null) {
                tools.add(createToolFromOperation(pathItem.getPatch(), path, "PATCH", collectionId, ns, openAPI));
            }
        }

        return tools;
    }

    private ToolCreateRequestDto createToolFromOperation(Operation operation,
                                                         String path,
                                                         String httpMethod,
                                                         Long collectionId,
                                                         String namespace,
                                                         OpenAPI openAPI) {
        String operationId = operation.getOperationId();
        String toolName;
        if (operationId != null && !operationId.isEmpty()) {
            toolName = namespace + "__" + sanitizeName(operationId);
        } else {
            toolName = namespace + "__" + sanitizePath(path) + "_" + httpMethod.toLowerCase();
        }

        List<ParamMappingDto> paramMappings = new ArrayList<>();

        // Path / query / header parameters
        if (operation.getParameters() != null) {
            for (Parameter param : operation.getParameters()) {
                if (param.getName() == null) {
                    continue;
                }
                paramMappings.add(new ParamMappingDto(
                        param.getName(),
                        param.getName(),
                        mapOpenApiTypeToMcpType(param.getSchema()),
                        param.getDescription(),
                        null,
                        param.getIn(),
                        param.getRequired() != null && param.getRequired(),
                        null
                ));
            }
        }

        // Request body — add a single "body" parameter
        RequestBody requestBody = operation.getRequestBody();
        if (requestBody != null && requestBody.getContent() != null) {
            MediaType jsonMedia = requestBody.getContent().get("application/json");
            String bodyType = "string";
            String bodyDescription = "Request body";
            if (jsonMedia != null && jsonMedia.getSchema() != null) {
                bodyType = mapOpenApiTypeToMcpType(jsonMedia.getSchema());
                if (jsonMedia.getSchema().getDescription() != null) {
                    bodyDescription = jsonMedia.getSchema().getDescription();
                }
            }
            boolean bodyRequired = requestBody.getRequired() != null && requestBody.getRequired();
            paramMappings.add(new ParamMappingDto(
                    "body",
                    "body",
                    bodyType,
                    bodyDescription,
                    null,
                    "body",
                    bodyRequired,
                    null
            ));
        }

        // Build description
        String description = operation.getDescription();
        if (description == null) {
            description = operation.getSummary();
        }
        if (description == null) {
            description = httpMethod + " " + path;
        }

        String displayName = operation.getSummary() != null ? operation.getSummary() : toolName;

        return new ToolCreateRequestDto(
                collectionId,
                toolName,
                displayName,
                description,
                "HTTP",
                10000,
                2,
                false,
                path,
                httpMethod,
                null,
                null,
                null,
                null,
                paramMappings
        );
    }

    private String sanitizeName(String name) {
        return name.replaceAll("[^a-zA-Z0-9_]", "_").toLowerCase();
    }

    private String sanitizePath(String path) {
        return path.replaceAll("[^a-zA-Z0-9]", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_|_$", "")
                .toLowerCase();
    }

    private String mapOpenApiTypeToMcpType(Schema<?> schema) {
        if (schema == null) {
            return "string";
        }
        String type = schema.getType();
        if (type == null) {
            return "string";
        }
        return switch (type) {
            case "integer" -> "integer";
            case "number" -> "number";
            case "boolean" -> "boolean";
            case "array" -> "array";
            case "object" -> "object";
            default -> "string";
        };
    }
}
