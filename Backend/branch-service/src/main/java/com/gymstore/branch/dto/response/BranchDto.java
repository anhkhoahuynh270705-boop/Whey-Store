package com.gymstore.branch.dto.response;

import java.time.LocalDateTime;

public record BranchDto(
        Long id,
        String code,
        String name,
        String address,
        String phone,
        String managerName,
        String email,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
