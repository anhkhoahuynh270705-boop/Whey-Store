package com.gymstore.gateway.dto.response;

import com.gymstore.gateway.enums.UserRole;

public record SampleAccount(
        String username,
        String email,
        String fullName,
        String password,
        UserRole role) {

}
