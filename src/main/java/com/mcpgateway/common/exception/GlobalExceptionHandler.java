package com.mcpgateway.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import reactor.core.publisher.Mono;

/**
 * Global exception handler for controller-level exceptions.
 * <p>
 * Note: exceptions thrown inside {@code ApiKeyAuthWebFilter} are handled by
 * the filter itself (direct response writing). This handler catches exceptions
 * that propagate from {@code @Controller} / {@code @RestController} methods,
 * including tool handlers that call {@code ApiKeyReactiveAuthenticationManager}
 * for authorization checks.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Standard error response body.
     *
     * @param error   machine-readable error code
     * @param message human-readable description
     */
    public record ErrorResponse(String error, String message) {}

    @ExceptionHandler(ApiKeyInvalidException.class)
    public Mono<ResponseEntity<ErrorResponse>> handleApiKeyInvalid(ApiKeyInvalidException e) {
        ErrorResponse response = new ErrorResponse("unauthorized", e.getMessage());
        return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response));
    }

    @ExceptionHandler(PolicyViolationException.class)
    public Mono<ResponseEntity<ErrorResponse>> handlePolicyViolation(PolicyViolationException e) {
        ErrorResponse response = new ErrorResponse("forbidden", e.getMessage());
        return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN).body(response));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public Mono<ResponseEntity<ErrorResponse>> handleNotFound(ResourceNotFoundException ex) {
        return Mono.just(ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse("not_found", ex.getMessage())));
    }

    @ExceptionHandler(ValidationException.class)
    public Mono<ResponseEntity<ErrorResponse>> handleValidation(ValidationException ex) {
        return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse("validation_error", ex.getMessage())));
    }

    @ExceptionHandler(ConflictException.class)
    public Mono<ResponseEntity<ErrorResponse>> handleConflict(ConflictException ex) {
        return Mono.just(ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse("conflict", ex.getMessage())));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ErrorResponse>> handleGeneral(Exception e) {
        ErrorResponse response = new ErrorResponse("internal_error", e.getMessage());
        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response));
    }
}
