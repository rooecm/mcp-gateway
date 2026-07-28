package com.mcpgateway.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * JWT issuing and validation core shared by the admin REST auth endpoints
 * ({@code /auth/**} in mcp-gateway-admin) and the {@code /manage/**} Bearer
 * authentication chain (SecurityConfig in mcp-gateway-server).
 * <p>
 * Two token types are issued, distinguished by the {@code tokenType} claim:
 * <ul>
 *   <li>{@code access} — 2 hours validity, accepted only by {@link #validateAccessToken}</li>
 *   <li>{@code refresh} — 7 days validity, accepted only by {@link #validateRefreshToken}</li>
 * </ul>
 * An access token can never be used as a refresh token and vice versa.
 * <p>
 * The HMAC signing key is read from {@code mcp.gateway.admin.jwt-secret}
 * (base64, at least 64 bytes). Sign/parse operations are wrapped in
 * {@code Mono.fromCallable().subscribeOn(boundedElastic)} to keep the
 * event loop free of CPU-bound crypto work.
 */
@Service
public class JwtTokenService {

    /** Access token type stored in the {@code tokenType} claim. */
    public static final String TYPE_ACCESS = "access";
    /** Refresh token type stored in the {@code tokenType} claim. */
    public static final String TYPE_REFRESH = "refresh";

    /** Access token validity: 2 hours. */
    public static final Duration ACCESS_TOKEN_TTL = Duration.ofHours(2);
    /** Refresh token validity: 7 days. */
    public static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    private static final String CLAIM_TOKEN_TYPE = "tokenType";

    private final SecretKey signingKey;

    public JwtTokenService(
            @Value("${mcp.gateway.admin.jwt-secret:"
                    + "bWNwLWdhdGV3YXktZGV2LWp3dC1zZWNyZXQtY2hhbmdlLW1lLWluLXByb2R1Y3Rpb24t"
                    + "MDEyMzQ1Njc4OWFiY2RlZmdoaWprbG1u}") String jwtSecret) {
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
    }

    /**
     * Issues an access token for the given username.
     *
     * @param username token subject
     * @return signed compact JWT
     */
    public Mono<String> generateAccessToken(String username) {
        return Mono.fromCallable(() -> createToken(username, TYPE_ACCESS, ACCESS_TOKEN_TTL))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Issues a refresh token for the given username.
     *
     * @param username token subject
     * @return signed compact JWT
     */
    public Mono<String> generateRefreshToken(String username) {
        return Mono.fromCallable(() -> createToken(username, TYPE_REFRESH, REFRESH_TOKEN_TTL))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Validates an access token and extracts its subject.
     *
     * @param token compact JWT
     * @return the username, or {@link InvalidTokenException} error signal when
     *         the token is invalid, expired or not an access token
     */
    public Mono<String> validateAccessToken(String token) {
        return Mono.fromCallable(() -> parseSubject(token, TYPE_ACCESS))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Validates a refresh token and extracts its subject.
     *
     * @param token compact JWT
     * @return the username, or {@link InvalidTokenException} error signal when
     *         the token is invalid, expired or not a refresh token
     */
    public Mono<String> validateRefreshToken(String token) {
        return Mono.fromCallable(() -> parseSubject(token, TYPE_REFRESH))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Synchronously creates a signed token. Exposed so tests can craft tokens
     * with arbitrary (e.g. already-elapsed) TTLs; production code should use
     * the reactive {@code generate*} variants.
     *
     * @param username  token subject
     * @param tokenType {@link #TYPE_ACCESS} or {@link #TYPE_REFRESH}
     * @param ttl       validity duration from now (may be negative for tests)
     * @return signed compact JWT
     */
    public String createToken(String username, String tokenType, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim(CLAIM_TOKEN_TYPE, tokenType)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(signingKey)
                .compact();
    }

    private String parseSubject(String token, String expectedType) {
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException("invalid or expired token", e);
        }
        if (!expectedType.equals(claims.get(CLAIM_TOKEN_TYPE, String.class))) {
            throw new InvalidTokenException("unexpected token type");
        }
        return claims.getSubject();
    }
}
