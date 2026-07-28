package com.mcpgateway.config;

import com.mcpgateway.security.jwt.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.config.EnableWebFlux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * /manage/** 安全链认证失败语义契约测试：
 * <ul>
 *   <li>Bearer token 无效/过期 → HTTP 200 + {"code":"9999"}（前端静默刷新契约）</li>
 *   <li>无凭证 → HTTP 401 + WWW-Authenticate: Basic（curl/脚本契约）</li>
 *   <li>Basic 凭证错误 → HTTP 401</li>
 *   <li>Basic 凭证正确 / Bearer token 有效 → 放行</li>
 * </ul>
 */
@SpringJUnitConfig(ManageSecurityFilterChainTest.TestConfig.class)
class ManageSecurityFilterChainTest {

    @Configuration
    @EnableWebFlux
    @Import({SecurityConfig.class, JwtTokenService.class})
    static class TestConfig {

        /** 嵌套 @RestController 由配置类内部类扫描自动注册，无需额外 @Bean */
        @RestController
        static class ManagePingController {
            @GetMapping("/manage/ping")
            Mono<String> ping() {
                return Mono.just("pong");
            }
        }
    }

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private JwtTokenService jwtTokenService;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToApplicationContext(applicationContext).build();
    }

    @Test
    void invalidBearerTokenYields200WithCode9999() {
        client.get().uri("/manage/ping")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-token")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("9999");
    }

    @Test
    void expiredBearerTokenYields200WithCode9999() {
        String expiredToken = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, Duration.ofSeconds(-60));
        client.get().uri("/manage/ping")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("9999");
    }

    @Test
    void missingCredentialsYields401WithBasicChallenge() {
        client.get().uri("/manage/ping")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueMatches(HttpHeaders.WWW_AUTHENTICATE, "Basic.*");
    }

    @Test
    void wrongBasicCredentialsYields401() {
        client.get().uri("/manage/ping")
                .headers(headers -> headers.setBasicAuth("admin", "wrong-password"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void correctBasicCredentialsPassesThrough() {
        client.get().uri("/manage/ping")
                .headers(headers -> headers.setBasicAuth("admin", "admin123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("pong");
    }

    @Test
    void validBearerTokenPassesThrough() {
        String validToken = jwtTokenService.createToken(
                "admin", JwtTokenService.TYPE_ACCESS, Duration.ofMinutes(5));
        client.get().uri("/manage/ping")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("pong");
    }
}
