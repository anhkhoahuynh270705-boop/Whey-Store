package com.gymstore.gateway.dto.response;

import com.gymstore.gateway.enums.UserRole;

public record UserAccountDto(
        String id,
        String username,
        String email,
        String fullName,
        String phone,
        UserRole role,
        String status,
        String createdAt,
        String address,
        String avatarUrl
) {
    @com.fasterxml.jackson.annotation.JsonProperty("userId")
    public String userId() { return id; }

    @com.fasterxml.jackson.annotation.JsonProperty("phoneNumber")
    public String phoneNumber() { return phone; }
}
