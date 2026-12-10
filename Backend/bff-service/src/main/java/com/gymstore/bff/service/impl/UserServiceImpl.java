package com.gymstore.bff.service.impl;

import com.gymstore.bff.dto.internal.UserAccountData;
import com.gymstore.bff.dto.request.AdminCreateUserRequest;
import com.gymstore.bff.dto.request.AdminUpdateUserRequest;
import com.gymstore.bff.dto.request.RegisterRequest;
import com.gymstore.bff.dto.request.UpdateProfileRequest;
import com.gymstore.bff.dto.response.UserAccountDto;
import com.gymstore.bff.enums.UserRole;
import com.gymstore.bff.helper.StringHelper;
import com.gymstore.bff.mapper.UserMapper;
import com.gymstore.bff.dao.AppUserDao;
import com.gymstore.bff.service.KeycloakUserService;
import com.gymstore.bff.service.UserService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserServiceImpl implements UserService {

    KeycloakUserService keycloakService;
    AppUserDao userDao;
    UserMapper userMapper;

    @Override
    public UserAccountDto register(RegisterRequest request) {
        String email = StringHelper.normalize(request.email());
        String username = StringHelper.normalize(request.username()).isBlank() ? email
                : StringHelper.normalize(request.username());
        String password = request.password();
        String fullName = StringHelper.normalize(request.fullName());
        String phone = StringHelper.normalize(request.phone());

        if (email.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Email và mật khẩu không được để trống");
        }

        String userId = keycloakService.createUser(username, email, fullName, phone, password, UserRole.CUSTOMER);

        UserAccountDto dto = userMapper.toDto(
                new UserAccountData(userId, username, email, fullName, phone, UserRole.CUSTOMER, "ACTIVE"));
        userDao.save(dto);

        log.info("Đã đăng ký tài khoản '{}'", username);
        return dto;
    }

    @Override
    public UserAccountDto getProfile(String userId, Map<String, Object> claims) {
        return userDao.findById(userId)
                .map(u -> backfillUsernameIfMissing(u, claims))
                .orElseGet(() -> buildDtoFromClaims(userId, claims));
    }

    @Override
    public UserAccountDto updateProfile(String userId, Map<String, Object> claims, UpdateProfileRequest request) {
        UserAccountDto existing = userDao.findById(userId)
                .map(u -> backfillUsernameIfMissing(u, claims))
                .orElseGet(() -> {
                    UserAccountDto created = buildDtoFromClaims(userId, claims);
                    userDao.save(created);
                    return created;
                });

        String fullName = request.fullName() != null ? StringHelper.normalize(request.fullName()) : existing.fullName();
        String email = request.email() != null && !request.email().isBlank()
                ? StringHelper.normalize(request.email())
                : existing.email();
        String phone = request.phone() != null ? StringHelper.normalize(request.phone()) : existing.phone();
        String address = request.address() != null ? request.address().trim() : existing.address();
        String avatarUrl = request.avatarUrl() != null
                ? (request.avatarUrl().isBlank() ? null : request.avatarUrl().trim())
                : existing.avatarUrl();
        UserRole role = existing.role() != null ? existing.role() : UserRole.CUSTOMER;

        email = resolveUpdatedEmail(email, existing);
        if (!userDao.update(userId, fullName, email, phone, role.name(), address, avatarUrl)) {
            throw new IllegalStateException("Không thể cập nhật thông tin tài khoản");
        }
        keycloakService.updateUser(userId, email, fullName, phone, role);

        log.info("Khách hàng '{}' đã cập nhật profile", existing.username());
        return new UserAccountDto(
                existing.id(),
                existing.username(),
                email,
                fullName,
                phone,
                role,
                existing.status(),
                existing.createdAt(),
                address,
                avatarUrl);
    }

    private UserAccountDto backfillUsernameIfMissing(UserAccountDto user, Map<String, Object> claims) {
        if (user.username() != null && !user.username().isBlank()) {
            return user;
        }
        String resolved = resolveUsername(user.id(), claims, user.email());
        if (resolved == null || resolved.isBlank()) {
            return user;
        }
        userDao.updateUsername(user.id(), resolved);
        return new UserAccountDto(
                user.id(),
                resolved,
                user.email(),
                user.fullName(),
                user.phone(),
                user.role(),
                user.status(),
                user.createdAt(),
                user.address(),
                user.avatarUrl());
    }

    private String resolveUsername(String userId, Map<String, Object> claims, String fallbackEmail) {
        String fromClaims = StringHelper.normalize(claimStr(claims, "preferred_username"));
        if (!fromClaims.isBlank()) {
            return fromClaims;
        }
        String fromKeycloak = StringHelper.normalize(keycloakService.getUsernameById(userId));
        if (!fromKeycloak.isBlank()) {
            return fromKeycloak;
        }
        return StringHelper.normalize(fallbackEmail);
    }

    private void ensureEmailAvailable(String email, String userId) {
        if (userDao.existsByEmailExcludingId(email, userId)) {
            throw new IllegalStateException("Email '" + email + "' đã được sử dụng bởi tài khoản khác");
        }
    }

    private String resolveUpdatedEmail(String requestedEmail, UserAccountDto existing) {
        String normalized = StringHelper.normalize(requestedEmail);
        if (normalized.equalsIgnoreCase(StringHelper.normalize(existing.email()))) {
            return existing.email();
        }
        ensureEmailAvailable(normalized, existing.id());
        return normalized;
    }

    @SuppressWarnings("unchecked")
    private UserAccountDto buildDtoFromClaims(String userId, Map<String, Object> claims) {
        String email = StringHelper.normalize(claimStr(claims, "email"));
        String username = resolveUsername(userId, claims, email);
        String given = StringHelper.normalize(claimStr(claims, "given_name"));
        String family = StringHelper.normalize(claimStr(claims, "family_name"));
        String fullName = (given + " " + family).trim();
        if (fullName.isBlank()) {
            fullName = StringHelper.normalize(claimStr(claims, "name"));
        }
        String phone = StringHelper.normalize(claimStr(claims, "phone_number"));

        UserRole role = UserRole.CUSTOMER;
        Object realmAccess = claims != null ? claims.get("realm_access") : null;
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof List<?> roles) {
            if (roles.contains("ADMIN")) {
                role = UserRole.ADMIN;
            } else if (roles.contains("STAFF")) {
                role = UserRole.STAFF;
            }
        }
        return new UserAccountDto(userId, username, email, fullName, phone, role, "ACTIVE", null, null, null);
    }

    private static String claimStr(Map<String, Object> claims, String key) {
        if (claims == null) {
            return "";
        }
        Object val = claims.get(key);
        return val instanceof String s ? s : "";
    }

    @Override
    public UserAccountDto adminCreate(AdminCreateUserRequest request) {
        String username = StringHelper.normalize(request.username());
        String email = StringHelper.normalize(request.email());
        String fullName = StringHelper.normalize(request.fullName());
        String password = (request.password() != null && !request.password().isBlank())
                ? request.password()
                : "123456";
        UserRole role = request.role() != null ? request.role() : UserRole.STAFF;

        if (username.isBlank() || email.isBlank()) {
            throw new IllegalArgumentException("Username và Email không được để trống");
        }

        String userId = keycloakService.createUser(username, email, fullName, "", password, role);

        UserAccountDto dto = userMapper.toDto(
                new UserAccountData(userId, username, email, fullName, null, role, "ACTIVE"));
        userDao.save(dto);

        log.info("Admin tạo tài khoản '{}' ({})", username, role.name());
        return dto;
    }

    @Override
    public List<UserAccountDto> listAll() {
        return userDao.findAll().stream()
                .map(u -> backfillUsernameIfMissing(u, null))
                .toList();
    }

    @Override
    public UserAccountDto getById(String id) {
        return userDao.findById(id)
                .map(u -> backfillUsernameIfMissing(u, null))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản: " + id));
    }

    @Override
    public UserAccountDto toggleStatus(String id) {
        UserAccountDto user = getById(id);
        String newStatus = "ACTIVE".equalsIgnoreCase(user.status()) ? "DISABLED" : "ACTIVE";

        keycloakService.setUserEnabled(id, "ACTIVE".equalsIgnoreCase(newStatus));
        userDao.updateStatus(id, newStatus);

        log.info("Đổi trạng thái '{}' → '{}'", user.username(), newStatus);
        return new UserAccountDto(
                user.id(),
                user.username(),
                user.email(),
                user.fullName(),
                user.phone(),
                user.role(),
                newStatus,
                user.createdAt(), user.address(), user.avatarUrl());
    }

    @Override
    public UserAccountDto update(String id, AdminUpdateUserRequest request) {
        UserAccountDto existing = getById(id);
        String fullName = StringHelper.normalize(request.fullName());
        String email = StringHelper.normalize(request.email());
        String phone = StringHelper.normalize(request.phone());
        UserRole role = request.role() != null ? request.role() : existing.role();

        String address = request.address() == null ? existing.address() : request.address().trim();
        email = resolveUpdatedEmail(email, existing);
        if (!userDao.update(id, fullName, email, phone, role != null ? role.name() : "CUSTOMER", address, existing.avatarUrl())) {
            throw new IllegalStateException("Không thể lưu thông tin tài khoản");
        }
        keycloakService.updateUser(id, email, fullName, phone, role);

        log.info("Đã cập nhật tài khoản userId='{}'", id);
        return new UserAccountDto(
                existing.id(),
                existing.username(),
                email,
                fullName,
                phone,
                role,
                existing.status(),
                existing.createdAt(), address, existing.avatarUrl());
    }

    @Override
    public void delete(String id) {
        keycloakService.deleteUser(id);
        userDao.deleteById(id);
        log.info("Đã xóa tài khoản userId='{}'", id);
    }

    @Override
    public void changePassword(String id, String newPassword) {
        keycloakService.resetPassword(id, newPassword);
        log.info("Đã đổi mật khẩu cho userId='{}'", id);
    }
}
