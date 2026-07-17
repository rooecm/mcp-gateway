package com.mcpgateway.security.policy;

import com.mcpgateway.entity.SecurityPolicyEntity;
import reactor.core.publisher.Mono;

/**
 * Strategy interface for evaluating a single security policy.
 * <p>
 * Each implementation handles one policy type (e.g. {@code RATE_LIMIT},
 * {@code IP_WHITELIST}). The {@code config} JSON stored on the
 * {@link SecurityPolicyEntity} is parsed by the implementation itself, keeping
 * the evaluator agnostic of concrete policy semantics.
 * <p>
 * Implementations should be annotated with {@code @Component} so that Spring
 * auto-discovers them and injects them into {@link ReactiveSecurityPolicyEvaluator}.
 *
 * @see ReactiveSecurityPolicyEvaluator
 */
public interface SecurityPolicy {

    /**
     * Returns the policy type this implementation handles.
     * <p>
     * The value must match the {@code type} column in the {@code security_policies}
     * table (e.g. {@code "RATE_LIMIT"}, {@code "IP_WHITELIST"},
     * {@code "TOOL_ACCESS"}, {@code "TIME_WINDOW"}).
     *
     * @return the policy type string
     */
    String getType();

    /**
     * Asynchronously evaluates this policy against the supplied context.
     * <p>
     * Implementations should parse the {@code config} JSON from
     * {@code policyEntity} and determine whether the request is allowed.
     * If the policy type is not applicable (e.g. insufficient context), the
     * implementation may return {@link PolicyResult#allowed()} to avoid
     * blocking the evaluation chain.
     *
     * @param context      the request-scoped evaluation context
     * @param policyEntity the database entity carrying the policy configuration
     * @return a {@code Mono} emitting a single {@link PolicyResult}
     */
    Mono<PolicyResult> evaluate(PolicyEvaluationContext context, SecurityPolicyEntity policyEntity);
}
