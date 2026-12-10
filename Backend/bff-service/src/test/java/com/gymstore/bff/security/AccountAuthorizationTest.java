package com.gymstore.bff.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

class AccountAuthorizationTest {
    @Test void customerCannotUseAdminRole() {
        var jwt = Jwt.withTokenValue("test").header("alg", "RS256").subject("customer")
                .claim("realm_access", Map.of("roles", List.of("CUSTOMER"))).build();
        assertThat(SecurityConfig.hasRole(new JwtAuthenticationToken(jwt, List.of()), "ADMIN")).isFalse();
    }
    @Test void recognizesKeycloakAdminRole() {
        var jwt = Jwt.withTokenValue("test").header("alg", "RS256").subject("admin")
                .claim("realm_access", Map.of("roles", List.of("ADMIN"))).build();
        assertThat(SecurityConfig.hasRole(new JwtAuthenticationToken(jwt, List.of()), "ADMIN")).isTrue();
    }
}
