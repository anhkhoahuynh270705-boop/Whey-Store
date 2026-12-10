package com.gymstore.bff.service;

import com.gymstore.bff.dto.request.AdminCreateUserRequest;
import com.gymstore.bff.dto.request.AdminUpdateUserRequest;
import com.gymstore.bff.dto.request.RegisterRequest;
import com.gymstore.bff.dto.request.UpdateProfileRequest;
import com.gymstore.bff.dto.response.UserAccountDto;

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
