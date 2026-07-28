package com.mcpgateway.security.jwt;

/**
 * Thrown when a JWT is malformed, has an invalid signature, is expired,
 * or carries an unexpected token type (e.g. a refresh token presented
 * where an access token is required).
 */
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException(String message) {
        super(message);
    }

    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
