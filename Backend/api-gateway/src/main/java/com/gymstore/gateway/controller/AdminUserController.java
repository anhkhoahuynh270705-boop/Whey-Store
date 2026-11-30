package com.gymstore.gateway.controller;

import com.gymstore.gateway.dto.request.AdminChangePasswordRequest;
import com.gymstore.gateway.dto.request.AdminCreateUserRequest;
import com.gymstore.gateway.dto.request.AdminUpdateUserRequest;
import com.gymstore.gateway.dto.response.UserAccountDto;
import com.gymstore.gateway.service.UserService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminUserController {

    UserService userService;

    @GetMapping
    public Mono<List<UserAccountDto>> listAll() {
        return Mono.fromCallable(userService::listAll);
    }

    @GetMapping("/{id}")
    public Mono<UserAccountDto> getById(@PathVariable String id) {
        return Mono.fromCallable(() -> userService.getById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<UserAccountDto> create(@RequestBody AdminCreateUserRequest request) {
        return Mono.fromCallable(() -> userService.adminCreate(request));
    }

    @PutMapping("/{id}")
    public Mono<UserAccountDto> update(@PathVariable String id, @jakarta.validation.Valid @RequestBody AdminUpdateUserRequest request) {
        return Mono.fromCallable(() -> userService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> delete(@PathVariable String id) {
        return Mono.fromRunnable(() -> userService.delete(id));
    }

    @PostMapping("/{id}/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> changePassword(@PathVariable String id, @RequestBody AdminChangePasswordRequest request) {
        return Mono.fromRunnable(() -> userService.changePassword(id, request.newPassword()));
    }

    @PostMapping("/{id}/toggle-status")
    public Mono<UserAccountDto> toggleStatus(@PathVariable String id) {
        return Mono.fromCallable(() -> userService.toggleStatus(id));
    }
}
