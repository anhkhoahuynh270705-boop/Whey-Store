package com.gymstore.gateway.service;

import com.gymstore.gateway.dto.request.AdminCreateUserRequest;
import com.gymstore.gateway.dto.request.AdminUpdateUserRequest;
import com.gymstore.gateway.dto.request.RegisterRequest;
import com.gymstore.gateway.dto.request.UpdateProfileRequest;
import com.gymstore.gateway.dto.response.UserAccountDto;

import java.util.List;
import java.util.Map;

public interface UserService {

    UserAccountDto register(RegisterRequest request);

    UserAccountDto getProfile(String userId, Map<String, Object> claims);

    UserAccountDto updateProfile(String userId, Map<String, Object> claims, UpdateProfileRequest request);

    UserAccountDto adminCreate(AdminCreateUserRequest request);

    List<UserAccountDto> listAll();

    UserAccountDto getById(String id);

    UserAccountDto toggleStatus(String id);

    UserAccountDto update(String id, AdminUpdateUserRequest request);

    void delete(String id);

    void changePassword(String id, String newPassword);
}
