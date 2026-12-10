package com.gymstore.bff.dto.request;

public record UpdateProfileRequest(
        String fullName,
        String email,
        String phone,
        String address,
        String avatarUrl
) {}
