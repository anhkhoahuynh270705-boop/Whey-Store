package com.gymstore.bff.dto.response;

import com.gymstore.bff.enums.UserRole;

public record SampleAccount(
        String username,
        String email,
        String fullName,
        String password,
        UserRole role) {

}
