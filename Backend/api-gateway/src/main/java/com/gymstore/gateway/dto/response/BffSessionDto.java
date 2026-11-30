package com.gymstore.gateway.dto.response;

import java.util.List;

public record BffSessionDto(
        boolean authenticated,
        String userId,
        String username,
        String fullName,
        String firstName,
        String lastName,
        String email,
        boolean emailVerified,
        String phone,
        String address,
        List<String> roles,
        String avatarUrl
        ) {

    public static BffSessionDto unauthenticated() {
        return new BffSessionDto(false, null, null, null, null, null, null, false, null, null, List.of(), null);
    }
}
