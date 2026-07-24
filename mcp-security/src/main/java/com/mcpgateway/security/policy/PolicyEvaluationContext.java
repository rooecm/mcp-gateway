package com.mcpgateway.security.policy;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Immutable context carrying request-scoped information that security policies
 * need during evaluation.
 * <p>
 * Instances are created per request and passed to each {@link SecurityPolicy}
 * along with the corresponding {@code SecurityPolicyEntity} from the database.
 *
 * @param apiKeyId  the database ID of the authenticated API key (may be {@code null} for anonymous)
 * @param clientId  the database ID of the owning client
 * @param toolId    the database ID of the tool being invoked
 * @param toolName  the unique name of the tool being invoked
 * @param protocol  the protocol of the tool (HTTP, MCP_NATIVE, …)
 * @param requestIp the originating IP address of the request
 */
@Getter
@AllArgsConstructor
public class PolicyEvaluationContext {

    private final Long apiKeyId;
    private final Long clientId;
    private final Long toolId;
    private final String toolName;
    private final String protocol;
    private final String requestIp;
}
