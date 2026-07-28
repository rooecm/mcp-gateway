package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.LoginRequestDto;
import com.mcpgateway.management.dto.RefreshTokenRequestDto;
import com.mcpgateway.management.service.AuthTokenService;
import com.mcpgateway.security.jwt.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * AuthController 的端点契约测试：登录成功 / 密码错误(1401) /
 * accessToken 过期(9999) / refreshToken 刷新成功 / refreshToken 无效(8888)。
 */
class AuthControllerTest {

    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                    .getBytes(StandardCharsets.UTF_8));

    private JwtTokenService jwtTokenService;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        jwtTokenService = new JwtTokenService(TEST_SECRET);
        AuthTokenService authTokenService = new AuthTokenService(jwtTokenService);
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        MapReactiveUserDetailsService userDetailsService = new MapReactiveUserDetailsService(
                User.withUsername("admin")
                        .password(passwordEncoder.encode("admin123"))
                        .roles("ADMIN")
                        .build());
        client = WebTestClient
                .bindToController(new AuthController(userDetailsService, passwordEncoder, authTokenService))
                .build();
    }

    @Test
    void loginWithValidCredentialsReturnsTokenPair() {
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new LoginRequestDto("admin", "admin123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("0000")
                .jsonPath("$.data.token").isNotEmpty()
                .jsonPath("$.data.refreshToken").isNotEmpty();
    }

    @Test
    void loginWithWrongPasswordReturns1401() {
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new LoginRequestDto("admin", "wrong-password"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("1401")
                .jsonPath("$.data").doesNotExist();
    }

    @Test
    void loginWithUnknownUserReturns1401() {
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new LoginRequestDto("nobody", "admin123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("1401");
    }

    @Test
    void getUserInfoWithValidTokenReturnsProfile() {
        String token = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, JwtTokenService.ACCESS_TOKEN_TTL);
        client.get().uri("/auth/getUserInfo")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("0000")
                .jsonPath("$.data.userId").isEqualTo("1")
                .jsonPath("$.data.userName").isEqualTo("admin")
                .jsonPath("$.data.roles[0]").isEqualTo("R_SUPER")
                .jsonPath("$.data.buttons").isEmpty();
    }

    @Test
    void getUserInfoWithExpiredTokenReturns9999() {
        String expired = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, Duration.ofSeconds(-10));
        client.get().uri("/auth/getUserInfo")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("9999");
    }

    @Test
    void getUserInfoWithoutTokenReturns9999() {
        client.get().uri("/auth/getUserInfo")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("9999");
    }

    @Test
    void refreshTokenWithValidRefreshTokenReturnsNewPair() {
        String refresh = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_REFRESH, JwtTokenService.REFRESH_TOKEN_TTL);
        client.post().uri("/auth/refreshToken")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new RefreshTokenRequestDto(refresh))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("0000")
                .jsonPath("$.data.token").isNotEmpty()
                .jsonPath("$.data.refreshToken").isNotEmpty();
    }

    @Test
    void refreshTokenWithInvalidTokenReturns8888() {
        client.post().uri("/auth/refreshToken")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new RefreshTokenRequestDto("not-a-jwt"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("8888");
    }

    @Test
    void refreshTokenWithAccessTokenReturns8888() {
        String access = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, JwtTokenService.ACCESS_TOKEN_TTL);
        client.post().uri("/auth/refreshToken")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new RefreshTokenRequestDto(access))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("8888");
    }
}
