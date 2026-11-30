package com.gymstore.gateway.security;

import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.server.DefaultServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

public class BffAuthorizationRequestResolver implements ServerOAuth2AuthorizationRequestResolver {

    private final DefaultServerOAuth2AuthorizationRequestResolver delegate;

    public BffAuthorizationRequestResolver(ReactiveClientRegistrationRepository repo) {
        this.delegate = new DefaultServerOAuth2AuthorizationRequestResolver(repo);
        this.delegate.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
    }

    @Override
    public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange) {
        return delegate.resolve(exchange).map(req -> customize(exchange, req));
    }

    @Override
    public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange, String clientRegistrationId) {
        return delegate.resolve(exchange, clientRegistrationId).map(req -> customize(exchange, req));
    }

    private OAuth2AuthorizationRequest customize(ServerWebExchange exchange, OAuth2AuthorizationRequest request) {
        var params = exchange.getRequest().getQueryParams();
        String prompt = params.getFirst("prompt");
        String loginHint = params.getFirst("login_hint");
        String action = params.getFirst("action");

        OAuth2AuthorizationRequest.Builder builder = OAuth2AuthorizationRequest.from(request);
        Map<String, Object> additionalParams = new HashMap<>(request.getAdditionalParameters());

        if (StringUtils.hasText(prompt)) {
            additionalParams.put("prompt", prompt);
        }
        if (StringUtils.hasText(loginHint)) {
            additionalParams.put("login_hint", loginHint);
        }
        if ("register".equalsIgnoreCase(action) && request.getAuthorizationUri() != null) {
            String regUri = request.getAuthorizationUri().replace("/protocol/openid-connect/auth", "/protocol/openid-connect/registrations");
            builder.authorizationUri(regUri);
        }

        return builder.additionalParameters(additionalParams).build();
    }
}
