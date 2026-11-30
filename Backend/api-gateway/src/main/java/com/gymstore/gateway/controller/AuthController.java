package com.gymstore.gateway.controller;

import com.gymstore.gateway.dto.request.RegisterRequest;
import com.gymstore.gateway.dto.request.UpdateProfileRequest;
import com.gymstore.gateway.dto.response.UserAccountDto;
import com.gymstore.gateway.service.KeycloakUserService;
import com.gymstore.gateway.service.EmailVerificationService;
import com.gymstore.gateway.service.UserService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController {

    UserService userService;
    KeycloakUserService keycloakService;
    EmailVerificationService emailVerificationService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<UserAccountDto> register(@RequestBody RegisterRequest request) {
        return Mono.fromCallable(() -> userService.register(request));
    }

    @GetMapping("/profile")
    public Mono<UserAccountDto> getProfile(Authentication auth) {
        return Mono.fromCallable(() -> {
            PrincipalClaims pc = extractClaims(auth);
            return userService.getProfile(pc.userId(), pc.claims());
        });
    }

    @PutMapping("/profile")
    public Mono<UserAccountDto> updateProfile(Authentication auth, @RequestBody UpdateProfileRequest request) {
        return Mono.fromCallable(() -> {
            PrincipalClaims pc = extractClaims(auth);
            return userService.updateProfile(pc.userId(), pc.claims(), request);
        });
    }

    @PostMapping("/profile/email-verification/send")
    public Mono<Map<String, Object>> sendEmailVerification(Authentication auth) {
        return Mono.fromCallable(() -> {
            PrincipalClaims pc = extractClaims(auth);
            return userService.getProfile(pc.userId(), pc.claims());
        }).flatMap(emailVerificationService::sendCode)
                .thenReturn(Map.of("success", true, "message", "Mã xác thực đã được gửi đến email của bạn"));
    }

    @PostMapping("/profile/email-verification/verify")
    public Mono<Map<String, Object>> verifyEmail(Authentication auth, @RequestBody VerifyEmailRequest request) {
        PrincipalClaims pc = extractClaims(auth);
        return Mono.fromCallable(() -> userService.getProfile(pc.userId(), pc.claims()))
                .flatMap(profile -> emailVerificationService.verifyCode(pc.userId(), profile.email(), request.code()))
                .thenReturn(Map.of("success", true, "emailVerified", true,
                        "message", "Email đã được xác thực thành công"));
    }

    public record VerifyEmailRequest(String code) {}

    @PostMapping("/logout")
    public Mono<Map<String, Object>> logout(@RequestBody Map<String, String> body) {
        return Mono.fromCallable(() -> {
            String refreshToken = body.get("refreshToken");
            if (refreshToken == null || refreshToken.isBlank()) {
                throw new IllegalArgumentException("refreshToken không được để trống");
            }
            keycloakService.revokeSession(refreshToken);
            return Map.<String, Object>of("success", true, "message", "Đã đăng xuất thành công");
        });
    }

    private static PrincipalClaims extractClaims(Authentication auth) {
        Object principal = auth != null ? auth.getPrincipal() : null;
        if (principal instanceof OidcUser oidc) {
            return new PrincipalClaims(oidc.getSubject(), oidc.getClaims());
        }
        if (principal instanceof Jwt jwt) {
            return new PrincipalClaims(jwt.getSubject(), jwt.getClaims());
        }
        throw new IllegalStateException("Phiên đăng nhập không hợp lệ");
    }

    private record PrincipalClaims(String userId, Map<String, Object> claims) {}
}
