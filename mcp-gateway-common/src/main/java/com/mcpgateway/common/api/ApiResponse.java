package com.mcpgateway.common.api;

/**
 * Unified REST API response envelope aligned with the Soybean Admin frontend
 * contract: {@code { code, msg, data }}.
 * <p>
 * The frontend treats {@link #SUCCESS_CODE} as success (configured via
 * {@code VITE_SERVICE_SUCCESS_CODE}); any other code is surfaced as a business
 * error with {@code msg} shown to the user. Codes 8888/8889, 7777/7778 and
 * 9999/9998/3333 are reserved by the frontend for logout / modal-logout /
 * token-refresh flows and must not be used for ordinary business errors.
 *
 * @param code business result code, {@code "0000"} for success
 * @param msg  human-readable message
 * @param data response payload, {@code null} on error or empty result
 * @param <T>  payload type
 */
public record ApiResponse<T>(String code, String msg, T data) {

    /** Success code expected by the frontend. */
    public static final String SUCCESS_CODE = "0000";

    /** Validation / bad request error code. */
    public static final String CODE_VALIDATION = "1400";
    /** Unauthorized error code. */
    public static final String CODE_UNAUTHORIZED = "1401";
    /** Forbidden error code. */
    public static final String CODE_FORBIDDEN = "1403";
    /** Resource not found error code. */
    public static final String CODE_NOT_FOUND = "1404";
    /** Conflict error code. */
    public static final String CODE_CONFLICT = "1409";
    /** Internal server error code. */
    public static final String CODE_INTERNAL_ERROR = "1500";

    /**
     * Access token invalid/expired code; triggers the frontend silent
     * token-refresh flow. Returned with HTTP 200.
     */
    public static final String CODE_TOKEN_EXPIRED = "9999";
    /**
     * Refresh token invalid/expired code; triggers the frontend logout flow.
     * Returned with HTTP 200.
     */
    public static final String CODE_REFRESH_TOKEN_INVALID = "8888";

    /**
     * Successful response with payload.
     *
     * @param data the payload
     * @param <T>  payload type
     * @return success envelope
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(SUCCESS_CODE, "success", data);
    }

    /**
     * Successful response without payload (e.g. delete operations).
     *
     * @return success envelope with {@code null} data
     */
    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(SUCCESS_CODE, "success", null);
    }

    /**
     * Error response.
     *
     * @param code business error code (must not collide with frontend reserved codes)
     * @param msg  human-readable error message
     * @param <T>  payload type
     * @return error envelope with {@code null} data
     */
    public static <T> ApiResponse<T> error(String code, String msg) {
        return new ApiResponse<>(code, msg, null);
    }
}
