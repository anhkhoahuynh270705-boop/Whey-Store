package com.gymstore.branch.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchRequest(
        @NotBlank @Size(max = 24) String code,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 500) String address,
        @NotBlank @Size(max = 32) String phone,
        @Size(max = 120) String managerName,
        @Email @Size(max = 160) String email,
        boolean active
) {}
