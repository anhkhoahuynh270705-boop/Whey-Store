package com.gymstore.gateway.security;

import com.gymstore.gateway.config.BffProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.server.WebFilterExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class BffLoginTest {
    @Test
    void redisAndRoutesRemainUnderSpringConfiguration() {
        var yaml = new org.springframework.beans.factory.config.YamlPropertiesFactoryBean();
        yaml.setResources(new org.springframework.core.io.ClassPathResource("application.yml"));
        var properties = yaml.getObject();
        assertThat(properties.getProperty("spring.session.redis.namespace")).isEqualTo("gymstore:bff:session");
        assertThat(properties.getProperty("spring.data.redis.host")).isNotBlank();
        assertThat(properties.getProperty("spring.cloud.gateway.routes[0].id")).isEqualTo("product-service");
        assertThat(properties.getProperty("bff.allowed-redirect-origins[1]")).isEqualTo("http://localhost:4201");
    }

    @Test
    void confidentialClientUsesS256AndPreservesLoginOptions() throws Exception {
        var client = ClientRegistration.withRegistrationId("keycloak")
                .clientId("gymstore-bff").clientSecret("test-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost:8080/login/oauth2/code/keycloak")
                .authorizationUri("http://localhost:8090/realms/gymstore/protocol/openid-connect/auth")
                .tokenUri("http://localhost:8090/token").scope("openid").build();
        var resolver = new BffAuthorizationRequestResolver(new InMemoryReactiveClientRegistrationRepository(client));
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(
                "http://localhost:8080/oauth2/authorization/keycloak?prompt=login&login_hint=staff"));
        var request = resolver.resolve(exchange).block();
        assertThat(request).isNotNull();
        String verifier = request.getAttribute("code_verifier");
        assertThat(verifier).isNotBlank();
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        assertThat(request.getAdditionalParameters()).containsEntry("code_challenge_method", "S256")
                .containsEntry("code_challenge", challenge).containsEntry("prompt", "login")
                .containsEntry("login_hint", "staff");
        assertThat(request.getAuthorizationRequestUri()).doesNotContain(verifier);
    }

    @Test
    void failedLoginStaysOnEachPortalAndClearsSavedRedirect() {
        for (int port : new int[]{4200, 4201, 4202}) {
            assertFailureRedirect("http://localhost:" + port + "/dashboard?old=value#fragment",
                    "http://localhost:" + port + "/login?authError=true");
        }
    }

    @Test
    void untrustedOrMissingRedirectUsesSafeFallback() {
        assertFailureRedirect("https://untrusted.example/dashboard", "http://localhost:4200/login?authError=true");
        assertFailureRedirect(null, "http://localhost:4200/login?authError=true");
    }

    private void assertFailureRedirect(String saved, String expected) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/login/oauth2/code/keycloak"));
        var session = exchange.getSession().block();
        if (saved != null) session.getAttributes().put(SecurityConfig.SESSION_REDIRECT_URI_ATTR, saved);
        new BffAuthenticationFailureHandler(new BffProperties()).onAuthenticationFailure(
                new WebFilterExchange(exchange, ignored -> Mono.empty()),
                new BadCredentialsException("test failure")).block();
        assertThat(exchange.getResponse().getStatusCode().value()).isEqualTo(302);
        assertThat(exchange.getResponse().getHeaders().getLocation().toString()).isEqualTo(expected);
        assertThat(session.getAttributes()).doesNotContainKey(SecurityConfig.SESSION_REDIRECT_URI_ATTR);
    }
}
