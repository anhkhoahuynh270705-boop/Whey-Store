package com.gymstore.gateway.service;

import com.gymstore.gateway.enums.UserRole;

public interface KeycloakUserService {

    String createUser(String username, String email, String fullName, String phone, String password, UserRole role);

    void sendVerificationEmail(String adminToken, String userId, String email);

    void setUserEnabled(String userId, boolean enabled);

    void updateUser(String userId, String email, String fullName, String phone, UserRole role);

    void setEmailVerified(String userId, boolean verified);

    void resetPassword(String userId, String newPassword);

    void deleteUser(String userId);

    void revokeSession(String refreshToken);

    String getUsernameById(String userId);

    boolean isAvailable();
}
