package com.gymstore.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "bff")
public class BffProperties {

    private String publicKeycloakUrl = "http://localhost:8090";
    private String defaultRedirectUri = "http://localhost:4200/home";
    private List<String> allowedRedirectOrigins = List.of(
            "http://localhost:4200",
            "http://localhost:4201",
            "http://localhost:4202",
            "http://localhost:8080"
    );

    /**
     * Validate redirectUri against allowed origins to prevent open-redirect attacks.
     */
    public String sanitizeRedirectUri(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return defaultRedirectUri;
        }
        try {
            URI uri = URI.create(candidate.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return defaultRedirectUri;
            }
            String origin = uri.getScheme() + "://" + uri.getHost()
                    + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
            if (allowedRedirectOrigins.contains(origin)) {
                return candidate.trim();
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to default redirect URI
        }
        return defaultRedirectUri;
    }
}
