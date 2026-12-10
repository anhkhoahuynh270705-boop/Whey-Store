package com.gymstore.bff.controller;

import com.gymstore.bff.config.BffProperties;
import com.gymstore.bff.config.BffSessionConfig;
import com.gymstore.bff.dto.response.BffSessionDto;
import com.gymstore.bff.dto.response.UserAccountDto;
import com.gymstore.bff.security.SecurityConfig;
import com.gymstore.bff.service.KeycloakUserService;
import com.gymstore.bff.service.EmailVerificationService;
import com.gymstore.bff.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebSession;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class BffAuthController {

    private final BffProperties bffProperties;
    private final UserService userService;
    private final KeycloakUserService keycloakService;
    private final EmailVerificationService emailVerificationService;
    private final ServerOAuth2AuthorizedClientRepository authorizedClientRepository;

    @GetMapping("/bff/login")
    public Mono<Void> login(
            @RequestParam(name = "redirect_uri", required = false) String redirectUri,
            @RequestParam(name = "prompt", required = false) String prompt,
            @RequestParam(name = "login_hint", required = false) String loginHint,
            @RequestParam(name = "action", required = false) String action,
            ServerWebExchange exchange) {

        String safeRedirect = bffProperties.sanitizeRedirectUri(redirectUri);

        return exchange.getSession().flatMap(session -> {
            session.getAttributes().put(SecurityConfig.SESSION_REDIRECT_URI_ATTR, safeRedirect);

            UriComponentsBuilder target = UriComponentsBuilder.fromPath("/oauth2/authorization/keycloak");
            if (StringUtils.hasText(prompt)) {
                target.queryParam("prompt", prompt);
            }
            if (StringUtils.hasText(loginHint)) {
                target.queryParam("login_hint", loginHint);
            }
            if (StringUtils.hasText(action)) {
                target.queryParam("action", action);
            }

            var response = exchange.getResponse();
            response.setStatusCode(HttpStatus.FOUND);
            response.getHeaders().setLocation(URI.create(target.toUriString()));
            return response.setComplete();
        });
    }

    @GetMapping("/session")
    public Mono<BffSessionDto> session(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return Mono.just(BffSessionDto.unauthenticated());
        }

        Object principal = auth.getPrincipal();
        if (principal instanceof OidcUser oidc) {
            return sessionWithVerification(oidc.getSubject(), oidc.getClaims());
        }
        if (principal instanceof Jwt jwt) {
            return sessionWithVerification(jwt.getSubject(), jwt.getClaims());
        }
        return Mono.just(BffSessionDto.unauthenticated());
    }

    private Mono<BffSessionDto> sessionWithVerification(String userId, Map<String, Object> claims) {
        return Mono.fromCallable(() -> buildSessionDto(userId, claims))
                .flatMap(session -> emailVerificationService.isVerified(userId, session.email())
                        .map(verified -> verified && !session.emailVerified()
                                ? new BffSessionDto(session.authenticated(), session.userId(), session.username(),
                                        session.fullName(), session.firstName(), session.lastName(), session.email(),
                                        true, session.phone(), session.address(), session.roles(), session.avatarUrl())
                                : session));
    }

    @PostMapping("/bff/logout")
    public Mono<Map<String, Object>> logout(
            @RequestParam(name = "redirect_uri", required = false) String redirectUri,
            Authentication auth,
            ServerWebExchange exchange) {

        String safeRedirect = bffProperties.sanitizeRedirectUri(redirectUri);

        Mono<Void> revokeToken = auth != null
                ? authorizedClientRepository.<OAuth2AuthorizedClient>loadAuthorizedClient("keycloak", auth, exchange)
                        .onErrorResume(e -> Mono.<OAuth2AuthorizedClient>empty())
                        .doOnNext(authorizedClient -> {
                            if (authorizedClient.getRefreshToken() != null) {
                                String refreshToken = authorizedClient.getRefreshToken().getTokenValue();
                                try {
                                    keycloakService.revokeSession(refreshToken);
                                } catch (Exception e) {
                                    log.warn("Failed to revoke Keycloak refresh token on BFF logout: {}", e.getMessage());
                                }
                            }
                        })
                        .then()
                : Mono.<Void>empty();

        String idTokenHint = null;
        if (auth instanceof OAuth2AuthenticationToken oauth && oauth.getPrincipal() instanceof OidcUser oidc && oidc.getIdToken() != null) {
            idTokenHint = oidc.getIdToken().getTokenValue();
        }

        UriComponentsBuilder endSession = UriComponentsBuilder
                .fromHttpUrl(bffProperties.getPublicKeycloakUrl() + "/realms/gymstore/protocol/openid-connect/logout")
                .queryParam("post_logout_redirect_uri", safeRedirect)
                .queryParam("client_id", "gymstore-bff");
        if (idTokenHint != null) {
            endSession.queryParam("id_token_hint", idTokenHint);
        }
        String logoutUrl = endSession.toUriString();

        // Expire cookie on client
        exchange.getResponse().addCookie(ResponseCookie.from(BffSessionConfig.SESSION_COOKIE_NAME, "")
                .httpOnly(true)
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build());

        return revokeToken
                .then(exchange.getSession().flatMap(WebSession::invalidate))
                .thenReturn(Map.<String, Object>of(
                        "success", true,
                        "logoutUrl", logoutUrl
                ));
    }

    @SuppressWarnings("unchecked")
    private BffSessionDto buildSessionDto(String userId, Map<String, Object> claims) {
        UserAccountDto dbProfile = null;
        try {
            dbProfile = userService.getProfile(userId, claims);
        } catch (Exception e) {
            log.debug("Could not load DB profile for {}: {}", userId, e.getMessage());
        }

        String username = firstNonBlank(dbProfile != null ? dbProfile.username() : null, str(claims.get("preferred_username")));
        String firstName = str(claims.get("given_name"));
        String lastName = str(claims.get("family_name"));
        String tokenFullName = firstNonBlank((firstName + " " + lastName).trim(), str(claims.get("name")));
        String fullName = firstNonBlank(dbProfile != null ? dbProfile.fullName() : null, tokenFullName);
        String email = firstNonBlank(dbProfile != null ? dbProfile.email() : null, str(claims.get("email")));
        String phone = firstNonBlank(dbProfile != null ? dbProfile.phone() : null, str(claims.get("phone_number")));
        String address = dbProfile != null ? dbProfile.address() : null;
        String tokenEmail = str(claims.get("email"));
        boolean sameEmailAsToken = email != null && tokenEmail != null && email.equalsIgnoreCase(tokenEmail);
        boolean emailVerified = sameEmailAsToken && Boolean.TRUE.equals(claims.get("email_verified"));
        String avatarUrl = firstNonBlank(dbProfile != null ? dbProfile.avatarUrl() : null, str(claims.get("picture")));

        List<String> roles = List.of();
        Object realmAccess = claims.get("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof List<?> rawRoles) {
            roles = rawRoles.stream().map(String::valueOf).toList();
        }

        return new BffSessionDto(
                true,
                userId,
                username,
                fullName,
                firstName,
                lastName,
                email,
                emailVerified,
                phone,
                address,
                roles,
                avatarUrl
        );
    }

    private static String str(Object o) {
        return o instanceof String s && !s.isBlank() ? s.trim() : null;
    }

    private static String firstNonBlank(String primary, String fallback) {
        return StringUtils.hasText(primary) ? primary.trim() : fallback;
    }
}
