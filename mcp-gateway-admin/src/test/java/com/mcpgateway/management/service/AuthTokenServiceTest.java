package com.mcpgateway.management.service;

import com.mcpgateway.security.jwt.InvalidTokenException;
import com.mcpgateway.security.jwt.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class AuthTokenServiceTest {

    /** 64 字节测试密钥（base64 编码后传入，与生产配置格式一致）。 */
    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                    .getBytes(StandardCharsets.UTF_8));

    private JwtTokenService jwtTokenService;
    private AuthTokenService authTokenService;

    @BeforeEach
    void setUp() {
        jwtTokenService = new JwtTokenService(TEST_SECRET);
        authTokenService = new AuthTokenService(jwtTokenService);
    }

    @Test
    void issueTokensReturnsValidAccessAndRefreshPair() {
        StepVerifier.create(authTokenService.issueTokens("admin"))
                .assertNext(pair -> {
                    assertThat(pair.token()).isNotBlank();
                    assertThat(pair.refreshToken()).isNotBlank();
                    assertThat(pair.token()).isNotEqualTo(pair.refreshToken());
                })
                .verifyComplete();
    }

    @Test
    void validateAccessTokenReturnsSubject() {
        String token = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, JwtTokenService.ACCESS_TOKEN_TTL);
        StepVerifier.create(authTokenService.validateAccessToken(token))
                .expectNext("admin")
                .verifyComplete();
    }

    @Test
    void expiredAccessTokenIsRejected() {
        String expired = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, Duration.ofSeconds(-10));
        StepVerifier.create(authTokenService.validateAccessToken(expired))
                .expectError(InvalidTokenException.class)
                .verify();
    }

    @Test
    void refreshTokenCannotBeUsedAsAccessToken() {
        String refresh = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_REFRESH, JwtTokenService.REFRESH_TOKEN_TTL);
        StepVerifier.create(authTokenService.validateAccessToken(refresh))
                .expectError(InvalidTokenException.class)
                .verify();
    }

    @Test
    void accessTokenCannotBeUsedAsRefreshToken() {
        String access = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, JwtTokenService.ACCESS_TOKEN_TTL);
        StepVerifier.create(authTokenService.validateRefreshToken(access))
                .expectError(InvalidTokenException.class)
                .verify();
    }

    @Test
    void garbageTokenIsRejected() {
        StepVerifier.create(authTokenService.validateAccessToken("not-a-jwt"))
                .expectError(InvalidTokenException.class)
                .verify();
    }

    @Test
    void tokenSignedWithDifferentKeyIsRejected() {
        JwtTokenService other = new JwtTokenService(Base64.getEncoder().encodeToString(
                "another-secret-key-another-secret-key-another-secret-key-abcdef"
                        .getBytes(StandardCharsets.UTF_8)));
        String foreign = other.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, JwtTokenService.ACCESS_TOKEN_TTL);
        StepVerifier.create(authTokenService.validateAccessToken(foreign))
                .expectError(InvalidTokenException.class)
                .verify();
    }
}
