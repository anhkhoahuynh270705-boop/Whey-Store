package com.gymstore.gateway.dto.request;

import com.gymstore.gateway.enums.UserRole;

public record AdminUpdateUserRequest(
        String fullName,
        String email,
        String phone,
        UserRole role,
        @jakarta.validation.constraints.Size(max = 1000) String address
) {}
