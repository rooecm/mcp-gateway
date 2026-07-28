package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.ApiResponse;
import com.mcpgateway.management.dto.LoginRequestDto;
import com.mcpgateway.management.dto.LoginTokenDto;
import com.mcpgateway.management.dto.RefreshTokenRequestDto;
import com.mcpgateway.management.dto.UserInfoDto;
import com.mcpgateway.management.service.AuthTokenService;
import com.mcpgateway.security.jwt.InvalidTokenException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * REST authentication endpoints for the Soybean Admin frontend.
 * <p>
 * All responses are wrapped in {@link ApiResponse} with HTTP 200; the
 * frontend dispatches on the business {@code code}:
 * <ul>
 *   <li>{@code 1401} — bad username/password on login</li>
 *   <li>{@code 9999} — access token invalid/expired (triggers silent refresh)</li>
 *   <li>{@code 8888} — refresh token invalid/expired (triggers logout)</li>
 * </ul>
 * Credentials are verified against the existing admin
 * {@code ReactiveUserDetailsService} + {@code PasswordEncoder} beans
 * (configured in mcp-gateway-server SecurityConfig).
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ADMIN_USER_ID = "1";
    private static final String ADMIN_ROLE = "R_SUPER";

    private final ReactiveUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;

    public AuthController(ReactiveUserDetailsService userDetailsService,
                          PasswordEncoder passwordEncoder,
                          AuthTokenService authTokenService) {
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
    }

    @PostMapping("/login")
    public Mono<ApiResponse<LoginTokenDto>> login(@RequestBody LoginRequestDto request) {
        if (request.userName() == null || request.password() == null) {
            return Mono.just(badCredentials());
        }
        return userDetailsService.findByUsername(request.userName())
                .flatMap(user -> Mono.fromCallable(
                                () -> passwordEncoder.matches(request.password(), user.getPassword()))
                        .subscribeOn(Schedulers.boundedElastic())
                        .flatMap(matches -> Boolean.TRUE.equals(matches)
                                ? authTokenService.issueTokens(user.getUsername()).map(ApiResponse::ok)
                                : Mono.just(AuthController.<LoginTokenDto>badCredentials())))
                .defaultIfEmpty(badCredentials());
    }

    @GetMapping("/getUserInfo")
    public Mono<ApiResponse<UserInfoDto>> getUserInfo(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        String token = extractBearerToken(authorization);
        if (token == null) {
            return Mono.just(ApiResponse.error(ApiResponse.CODE_TOKEN_EXPIRED, "token expired"));
        }
        return authTokenService.validateAccessToken(token)
                .map(username -> ApiResponse.ok(
                        new UserInfoDto(ADMIN_USER_ID, username, List.of(ADMIN_ROLE), List.of())))
                .onErrorReturn(InvalidTokenException.class,
                        ApiResponse.error(ApiResponse.CODE_TOKEN_EXPIRED, "token expired"));
    }

    @PostMapping("/refreshToken")
    public Mono<ApiResponse<LoginTokenDto>> refreshToken(@RequestBody RefreshTokenRequestDto request) {
        if (request.refreshToken() == null || request.refreshToken().isBlank()) {
            return Mono.just(refreshTokenInvalid());
        }
        return authTokenService.validateRefreshToken(request.refreshToken())
                .flatMap(username -> authTokenService.issueTokens(username).map(ApiResponse::ok))
                .onErrorReturn(InvalidTokenException.class, refreshTokenInvalid());
    }

    private static <T> ApiResponse<T> badCredentials() {
        return ApiResponse.error(ApiResponse.CODE_UNAUTHORIZED, "invalid username or password");
    }

    private static <T> ApiResponse<T> refreshTokenInvalid() {
        return ApiResponse.error(ApiResponse.CODE_REFRESH_TOKEN_INVALID,
                "refresh token invalid or expired");
    }

    private static String extractBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
