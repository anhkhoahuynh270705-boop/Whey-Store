package com.gymstore.bff.security;

import com.gymstore.bff.config.BffProperties;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

/**
 * Return failed authentication to the portal that initiated it.
 */
@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BffAuthenticationFailureHandler implements ServerAuthenticationFailureHandler {

    BffProperties properties;

    @Override
    public Mono<Void> onAuthenticationFailure(WebFilterExchange filterExchange, AuthenticationException exception) {
        log.warn("BFF OAuth2 authentication failed: {}", exception.getMessage(), exception);
        var exchange = filterExchange.getExchange();
        return exchange.getSession().flatMap(session -> {
            String saved = session.getAttribute(SecurityConfig.SESSION_REDIRECT_URI_ATTR);
            session.getAttributes().remove(SecurityConfig.SESSION_REDIRECT_URI_ATTR);
            var target = UriComponentsBuilder.fromUriString(properties.sanitizeRedirectUri(saved))
                    .replacePath("/login")
                    .replaceQuery(null)
                    .fragment(null)
                    .queryParam("authError", "true")
                    .build().toUri();
            exchange.getResponse().setStatusCode(HttpStatus.FOUND);
            exchange.getResponse().getHeaders().setLocation(target);
            return exchange.getResponse().setComplete();
        });
    }
}
