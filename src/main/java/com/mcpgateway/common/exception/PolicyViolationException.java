package com.mcpgateway.common.exception;

/**
 * Thrown when a security policy is violated (e.g., unauthorized tool access).
 */
public class PolicyViolationException extends RuntimeException {

    public PolicyViolationException(String message) {
        super(message);
    }
}
