package com.mcpgateway.management.service;

import com.mcpgateway.management.dto.LoginTokenDto;
import com.mcpgateway.security.jwt.JwtTokenService;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Admin auth token facade over the shared {@link JwtTokenService} core
 * (mcp-gateway-common), assembling access/refresh token pairs for the
 * {@code /auth/**} REST endpoints.
 * <p>
 * Access tokens are valid for 2 hours, refresh tokens for 7 days; the two
 * types are not interchangeable (enforced by the {@code tokenType} claim).
 */
@Service
public class AuthTokenService {

    private final JwtTokenService jwtTokenService;

    public AuthTokenService(JwtTokenService jwtTokenService) {
        this.jwtTokenService = jwtTokenService;
    }

    /**
     * Issues a fresh access + refresh token pair for the given username.
     *
     * @param username token subject
     * @return token pair
     */
    public Mono<LoginTokenDto> issueTokens(String username) {
        return Mono.zip(
                jwtTokenService.generateAccessToken(username),
                jwtTokenService.generateRefreshToken(username))
            .map(tokens -> new LoginTokenDto(tokens.getT1(), tokens.getT2()));
    }

    /**
     * Validates an access token.
     *
     * @param token compact JWT
     * @return the username, or {@code InvalidTokenException} error signal
     */
    public Mono<String> validateAccessToken(String token) {
        return jwtTokenService.validateAccessToken(token);
    }

    /**
     * Validates a refresh token.
     *
     * @param token compact JWT
     * @return the username, or {@code InvalidTokenException} error signal
     */
    public Mono<String> validateRefreshToken(String token) {
        return jwtTokenService.validateRefreshToken(token);
    }
}
