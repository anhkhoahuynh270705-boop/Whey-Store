package com.gymstore.bff.filter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Global filter: relay Authorization (Bearer JWT) header đến tất cả downstream
 * services. Spring Cloud Gateway với oauth2-resource-server mode không tự động
 * forward header này. Global filter (BFF Token Relay): 1. If an Authorization
 * header is already present, relays it. 2. Otherwise, if the user has a BFF
 * OAuth2 session cookie, resolves (and refreshes if needed) the access token
 * from Redis-backed OAuth2AuthorizedClient and attaches `Authorization: Bearer
 * ...` before forwarding to downstream microservices.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthorizationRelayFilter implements GlobalFilter, Ordered {

    private final ReactiveOAuth2AuthorizedClientManager authorizedClientManager;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader != null && !authHeader.isBlank()) {
            ServerHttpRequest mutated = exchange.getRequest().mutate()
                    .header(HttpHeaders.AUTHORIZATION, authHeader)
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        }

        return ReactiveSecurityContextHolder.getContext()
                .mapNotNull(SecurityContext::getAuthentication)
                .filter(OAuth2AuthenticationToken.class::isInstance)
                .cast(OAuth2AuthenticationToken.class)
                .flatMap(oauthToken -> {
                    OAuth2AuthorizeRequest authorizeRequest = OAuth2AuthorizeRequest
                            .withClientRegistrationId(oauthToken.getAuthorizedClientRegistrationId())
                            .principal(oauthToken)
                            .attribute(ServerWebExchange.class.getName(), exchange)
                            .build();
                    return authorizedClientManager.authorize(authorizeRequest)
                            .map(client -> client.getAccessToken().getTokenValue())
                            .switchIfEmpty(Mono.error(new org.springframework.web.server.ResponseStatusException(
                                    org.springframework.http.HttpStatus.UNAUTHORIZED, "Session token unavailable")));
                })
                .map(token -> {
                    ServerHttpRequest mutated = exchange.getRequest().mutate()
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .build();
                    return exchange.mutate().request(mutated).build();
                })
                .onErrorResume(err -> {
                    log.warn("BFF token relay/refresh failed");
                    return Mono.error(new org.springframework.web.server.ResponseStatusException(
                            org.springframework.http.HttpStatus.UNAUTHORIZED, "Please sign in again"));
                })
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
