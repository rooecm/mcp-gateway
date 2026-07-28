package com.mcpgateway.security.jwt;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import reactor.core.publisher.Mono;

/**
 * Authenticates Bearer credentials on {@code /manage/**} by validating the
 * access token via the shared {@link JwtTokenService} (mcp-gateway-common).
 * <p>
 * Deliberately NOT registered as a Spring bean: a context-level
 * {@code ReactiveAuthenticationManager} bean would be picked up as the
 * default manager by {@code ServerHttpSecurity} and break the HTTP Basic
 * fallback and the console form login. It is instantiated directly in
 * {@code SecurityConfig}.
 */
public class JwtReactiveAuthenticationManager implements ReactiveAuthenticationManager {

    private final JwtTokenService jwtTokenService;

    public JwtReactiveAuthenticationManager(JwtTokenService jwtTokenService) {
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        String token = String.valueOf(authentication.getCredentials());
        return jwtTokenService.validateAccessToken(token)
                .<Authentication>map(username -> new UsernamePasswordAuthenticationToken(
                        username, token, AuthorityUtils.createAuthorityList("ROLE_ADMIN")))
                .onErrorMap(InvalidTokenException.class,
                        e -> new BadCredentialsException("token expired", e));
    }
}
