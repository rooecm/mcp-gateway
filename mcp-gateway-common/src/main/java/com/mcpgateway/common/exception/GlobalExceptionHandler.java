package com.mcpgateway.common.exception;

import com.mcpgateway.common.api.ApiResponse;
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
 * <p>
 * Response bodies use the {@link ApiResponse} envelope so the frontend can
 * surface {@code msg} directly; HTTP status codes are preserved for
 * non-browser API consumers.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiKeyInvalidException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleApiKeyInvalid(ApiKeyInvalidException e) {
        return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(ApiResponse.error(ApiResponse.CODE_UNAUTHORIZED, e.getMessage())));
    }

    @ExceptionHandler(PolicyViolationException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handlePolicyViolation(PolicyViolationException e) {
        return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.error(ApiResponse.CODE_FORBIDDEN, e.getMessage())));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleNotFound(ResourceNotFoundException ex) {
        return Mono.just(ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ApiResponse.CODE_NOT_FOUND, ex.getMessage())));
    }

    @ExceptionHandler(ValidationException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleValidation(ValidationException ex) {
        return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.error(ApiResponse.CODE_VALIDATION, ex.getMessage())));
    }

    @ExceptionHandler(ConflictException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleConflict(ConflictException ex) {
        return Mono.just(ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ApiResponse.CODE_CONFLICT, ex.getMessage())));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleGeneral(Exception e) {
        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error(ApiResponse.CODE_INTERNAL_ERROR, e.getMessage())));
    }
}
