package com.gymstore.bff.security;

import com.gymstore.bff.config.BffProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint;
import org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler;
import reactor.core.publisher.Mono;

import java.net.URI;

@Configuration
@EnableWebFluxSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    public static final String SESSION_REDIRECT_URI_ATTR = "BFF_REDIRECT_URI";

    private final ReactiveClientRegistrationRepository clientRegistrationRepository;
    private final BffProperties bffProperties;

    @Bean
    SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http
            .cors(Customizer.withDefaults())
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
            .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(new HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeExchange(ex -> ex
                .pathMatchers(HttpMethod.OPTIONS).permitAll()
                .pathMatchers("/oauth2/**", "/login/**").permitAll()
                .pathMatchers("/api/auth/session", "/api/auth/bff/**").permitAll()
                .pathMatchers("/api/ai/**").permitAll()
                .pathMatchers("/ws/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/payments/vnpay/ipn", "/api/payments/vnpay/return").permitAll()
                .pathMatchers("/actuator/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/products", "/api/products/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/categories", "/api/categories/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/brands", "/api/brands/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/inventory/**").permitAll()
                .pathMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/admin/users", "/api/admin/users/**")
                    .access((auth, context) -> auth.map(value -> new org.springframework.security.authorization.AuthorizationDecision(
                            hasRole(value, "ADMIN") || hasRole(value, "STAFF")))
                            .defaultIfEmpty(new org.springframework.security.authorization.AuthorizationDecision(false)))
                .pathMatchers("/api/admin/users", "/api/admin/users/**")
                    .access((auth, context) -> auth.map(value -> new org.springframework.security.authorization.AuthorizationDecision(hasRole(value, "ADMIN")))
                            .defaultIfEmpty(new org.springframework.security.authorization.AuthorizationDecision(false)))
                .pathMatchers(HttpMethod.POST, "/api/cart/merge").authenticated()
                .pathMatchers("/api/cart", "/api/cart/**").permitAll()
                .anyExchange().authenticated())
            .oauth2Login(oauth2 -> oauth2
                .authorizationRequestResolver(new BffAuthorizationRequestResolver(clientRegistrationRepository))
                .authenticationSuccessHandler(bffAuthenticationSuccessHandler())
                .authenticationFailureHandler(new BffAuthenticationFailureHandler(bffProperties)))
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> {}));
        return http.build();
    }

    static boolean hasRole(org.springframework.security.core.Authentication auth, String role) {
        Object principal = auth.getPrincipal();
        java.util.Map<String, Object> claims = principal instanceof org.springframework.security.oauth2.core.oidc.user.OidcUser oidc
                ? oidc.getClaims() : principal instanceof org.springframework.security.oauth2.jwt.Jwt jwt
                ? jwt.getClaims() : java.util.Map.of();
        return auth.isAuthenticated() && claims.get("realm_access") instanceof java.util.Map<?, ?> realm
                && realm.get("roles") instanceof java.util.Collection<?> roles && roles.contains(role);
    }

    private ServerAuthenticationSuccessHandler bffAuthenticationSuccessHandler() {
        return (webFilterExchange, authentication) ->
            webFilterExchange.getExchange().getSession().flatMap(session -> {
                String saved = session.getAttribute(SESSION_REDIRECT_URI_ATTR);
                session.getAttributes().remove(SESSION_REDIRECT_URI_ATTR);
                String target = bffProperties.sanitizeRedirectUri(saved);
                var response = webFilterExchange.getExchange().getResponse();
                response.setStatusCode(HttpStatus.FOUND);
                response.getHeaders().setLocation(URI.create(target));
                return response.setComplete();
            });
    }
}
