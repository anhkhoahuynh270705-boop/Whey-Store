package com.gymstore.gateway.dto.request;

public record RegisterRequest(
        String username,
        String email,
        String password,
        String fullName,
        String phone
) {}
