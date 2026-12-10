package com.gymstore.bff.security;

import com.gymstore.bff.filter.AuthorizationRelayFilter;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TokenRelayTest {
    final ReactiveOAuth2AuthorizedClientManager manager = mock(ReactiveOAuth2AuthorizedClientManager.class);
    final AuthorizationRelayFilter filter = new AuthorizationRelayFilter(manager);
    final OAuth2AuthenticationToken auth = new OAuth2AuthenticationToken(
            new DefaultOAuth2User(List.of(), Map.of("sub", "customer"), "sub"), List.of(), "keycloak");

    @Test void resolvesAndRelaysSessionAccessToken() {
        var registration = ClientRegistration.withRegistrationId("keycloak").clientId("bff")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost:8080/callback").authorizationUri("http://idp/auth").tokenUri("http://idp/token").build();
        var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "refreshed-token", Instant.now(), Instant.now().plusSeconds(60));
        when(manager.authorize(any())).thenReturn(Mono.just(new OAuth2AuthorizedClient(registration, "customer", token)));
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/orders"));
        GatewayFilterChain chain = downstream -> {
            assertThat(downstream.getRequest().getHeaders().getFirst("Authorization")).isEqualTo("Bearer refreshed-token");
            return Mono.empty();
        };
        filter.filter(exchange, chain).contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)).block();
        verify(manager).authorize(any());
    }
    @Test void failedRefreshDoesNotForwardAnAnonymousRequest() {
        when(manager.authorize(any())).thenReturn(Mono.error(new IllegalStateException("expired")));
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/api/orders"));
        var chain = mock(GatewayFilterChain.class);
        assertThatThrownBy(() -> filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)).block())
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(401));
        verifyNoInteractions(chain);
    }
    @Test void publicRequestsDoNotAcquireTokens() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/products"));
        filter.filter(exchange, request -> {
            assertThat(request.getRequest().getHeaders().getFirst("Authorization")).isNull();
            return Mono.empty();
        }).block();
        verifyNoInteractions(manager);
    }
}
