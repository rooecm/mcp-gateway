package com.mcpgateway.common.exception;

/**
 * Thrown when an API key is invalid, inactive, or expired during authentication.
 */
public class ApiKeyInvalidException extends RuntimeException {

    public ApiKeyInvalidException(String message) {
        super(message);
    }
}
