package com.gymstore.bff.dto.internal;

import com.gymstore.bff.enums.UserRole;

/** Internal data carrier — dùng để truyền dữ liệu giữa service và mapper, không expose ra ngoài. */
public record UserAccountData(
        String userId,
        String username,
        String email,
        String fullName,
        String phone,
        UserRole role,
        String status
) {}
