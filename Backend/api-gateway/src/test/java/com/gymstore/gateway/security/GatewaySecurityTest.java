package com.gymstore.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import static org.mockito.Mockito.when;

@WebFluxTest
@Import(SecurityConfig.class)
class GatewaySecurityTest {
    @Autowired WebTestClient client;
    @MockBean ReactiveJwtDecoder decoder;

    @Test void sessionCookieDoesNotAuthenticateAtGateway() {
        client.get().uri("/api/orders").cookie("GYMSTORE_SESSION", "browser-session")
                .exchange().expectStatus().isUnauthorized().expectHeader().doesNotExist("Set-Cookie")
                .expectHeader().doesNotExist("Location");
    }
    @Test void relayedJwtPassesSecurityBoundary() {
        when(decoder.decode("access-token")).thenReturn(Mono.just(Jwt.withTokenValue("access-token")
                .header("alg", "RS256").subject("customer").build()));
        // No downstream route in this slice: 404 proves authentication passed, without a session.
        client.get().uri("/api/orders").headers(h -> h.setBearerAuth("access-token"))
                .exchange().expectStatus().isNotFound().expectHeader().doesNotExist("Set-Cookie");
    }
    @Test void publicCatalogDoesNotRequireSession() {
        client.get().uri("/api/products").exchange().expectStatus().isNotFound();
    }
}
