package com.gymstore.bff.dto.request;

import com.gymstore.bff.enums.UserRole;

public record AdminCreateUserRequest(
        String username,
        String email,
        String password,
        String fullName,
        UserRole role
) {}
