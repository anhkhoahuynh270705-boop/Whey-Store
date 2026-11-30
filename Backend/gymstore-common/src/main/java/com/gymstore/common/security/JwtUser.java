package com.gymstore.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

public final class JwtUser {

    private JwtUser() {}

    /** Lấy Jwt hiện tại nếu đã xác thực. */
    public static Optional<Jwt> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }

    /** subject (user id trong Keycloak). */
    public static String userId() {
        return current().map(j -> j.getSubject()).orElse(null);
    }

    /** preferred_username. */
    public static String username() {
        return current().map(j -> j.getClaimAsString("preferred_username")).orElse(null);
    }

    /** email. */
    public static String email() {
        return current().map(j -> j.getClaimAsString("email")).orElse(null);
    }

    /** fullName (kết hợp given + family). */
    public static String fullName() {
        return current().map(j -> {
            String given = j.getClaimAsString("given_name");
            String family = j.getClaimAsString("family_name");
            if (given == null) given = "";
            if (family == null) family = "";
            String name = (given + " " + family).trim();
            return name.isBlank() ? username() : name;
        }).orElse(null);
    }

    /** Kiểm tra user hiện tại có vai trò STAFF hoặc ADMIN không. */
    public static boolean isStaffOrAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return "ROLE_ADMIN".equals(role) || "ROLE_STAFF".equals(role)
                    || "ADMIN".equals(role) || "STAFF".equals(role);
        });
    }
}
