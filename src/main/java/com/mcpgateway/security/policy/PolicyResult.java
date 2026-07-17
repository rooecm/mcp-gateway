package com.mcpgateway.security.policy;

/**
 * Result of a security policy evaluation.
 * <p>
 * An evaluation either allows the request or denies it with a human-readable reason.
 * The {@link #isDenied()} convenience method simplifies reactive predicates
 * (e.g. {@code Flux.takeUntil(PolicyResult::isDenied)}).
 *
 * @param isAllowed {@code true} if the policy permits the request, {@code false} otherwise
 * @param reason    a human-readable denial reason, or {@code null} when allowed
 */
public record PolicyResult(boolean isAllowed, String reason) {

    /**
     * Factory for a positive evaluation result.
     *
     * @return a result indicating the request is allowed
     */
    public static PolicyResult allowed() {
        return new PolicyResult(true, null);
    }

    /**
     * Factory for a negative evaluation result.
     *
     * @param reason the human-readable reason the request was denied
     * @return a result indicating the request is denied
     */
    public static PolicyResult denied(String reason) {
        return new PolicyResult(false, reason);
    }

    /**
     * Convenience predicate for reactive filtering.
     *
     * @return {@code true} if this result represents a denial
     */
    public boolean isDenied() {
        return !isAllowed;
    }
}
