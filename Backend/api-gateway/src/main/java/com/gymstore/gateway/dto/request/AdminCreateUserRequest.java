package com.gymstore.gateway.dto.request;

import com.gymstore.gateway.enums.UserRole;

public record AdminCreateUserRequest(
        String username,
        String email,
        String password,
        String fullName,
        UserRole role
) {}
