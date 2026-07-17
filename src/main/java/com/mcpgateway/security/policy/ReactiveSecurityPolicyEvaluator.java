package com.mcpgateway.security.policy;

import com.mcpgateway.entity.SecurityPolicyEntity;
import com.mcpgateway.repository.SecurityPolicyRepository;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reactive security policy evaluator.
 * <p>
 * Queries the database for all applicable policies (both API-key-specific and
 * global) and evaluates them in priority order. Evaluation short-circuits as
 * soon as a policy returns a denial — remaining policies are not executed.
 * <p>
 * Policies are looked up by type from a map built at construction time from all
 * Spring-managed {@link SecurityPolicy} beans. Policy entities whose type has
 * no matching implementation are silently skipped.
 *
 * @see SecurityPolicy
 * @see PolicyResult
 */
@Component
public class ReactiveSecurityPolicyEvaluator {

    private final SecurityPolicyRepository policyRepository;
    private final Map<String, SecurityPolicy> policyMap;

    /**
     * Constructs the evaluator with the policy repository and all auto-discovered
     * {@link SecurityPolicy} implementations.
     *
     * @param policyRepository the R2DBC repository for querying security policies
     * @param policies         all Spring-managed {@code SecurityPolicy} beans
     */
    public ReactiveSecurityPolicyEvaluator(
            SecurityPolicyRepository policyRepository,
            List<SecurityPolicy> policies) {
        this.policyRepository = policyRepository;
        this.policyMap = policies.stream()
                .collect(Collectors.toMap(SecurityPolicy::getType, Function.identity()));
    }

    /**
     * Evaluates all applicable security policies for the given context.
     * <p>
     * Policies are fetched from the database (ordered by priority ascending) and
     * evaluated sequentially via {@code concatMap}. The {@code takeUntil}
     * operator short-circuits the chain on the first denial, and {@code last}
     * returns either that denial or {@link PolicyResult#allowed()} if all
     * policies passed.
     *
     * @param context the request-scoped evaluation context
     * @return a {@code Mono} emitting a single {@link PolicyResult}
     */
    public Mono<PolicyResult> evaluate(PolicyEvaluationContext context) {
        return policyRepository.findApplicablePolicies(context.getApiKeyId())
                .concatMap(entity -> {
                    SecurityPolicy policy = policyMap.get(entity.getType());
                    if (policy == null) {
                        return Mono.just(PolicyResult.allowed());
                    }
                    return policy.evaluate(context, entity);
                })
                .takeUntil(PolicyResult::isDenied)
                .last(PolicyResult.allowed());
    }
}
