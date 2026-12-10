package com.gymstore.bff.service;

import com.gymstore.bff.dto.response.UserAccountDto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;

@Service
public class EmailVerificationService {

    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final ReactiveStringRedisTemplate redis;
    private final KeycloakUserService keycloakUserService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final WebClient webClient = WebClient.builder().build();

    private final String notificationServiceUrl;
    private final String internalApiKey;

    public EmailVerificationService(
            ReactiveStringRedisTemplate redis,
            KeycloakUserService keycloakUserService,
            @Value("${services.notification:http://localhost:8087}") String notificationServiceUrl,
            @Value("${app.internal-api-key:}") String internalApiKey) {
        this.redis = redis;
        this.keycloakUserService = keycloakUserService;
        this.notificationServiceUrl = notificationServiceUrl;
        this.internalApiKey = internalApiKey;
    }

    public Mono<Void> sendCode(UserAccountDto user) {
        if (user.email() == null || user.email().isBlank()) {
            return Mono.error(new IllegalStateException("Tài khoản chưa có địa chỉ email"));
        }
        String userId = user.id();
        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        String codeKey = codeKey(userId);
        String cooldownKey = cooldownKey(userId);
        return redis.opsForValue().setIfAbsent(cooldownKey, "1", RESEND_COOLDOWN)
                .flatMap(allowed -> {
                    if (!Boolean.TRUE.equals(allowed)) {
                        return Mono.error(new IllegalStateException("Vui lòng đợi 60 giây trước khi gửi mã mới"));
                    }
                    return redis.opsForValue().set(codeKey, hash(userId, user.email(), code), CODE_TTL)
                            .then(redis.delete(attemptKey(userId)))
                            .then(webClient.post()
                                    .uri(notificationServiceUrl + "/internal/email/verification-code")
                                    .header("X-Internal-Api-Key", internalApiKey)
                                    .bodyValue(Map.of("to", user.email(), "code", code))
                                    .retrieve()
                                    .onStatus(HttpStatusCode::isError, response -> Mono.error(
                                            new IllegalStateException("Notification service không gửi được email")))
                                    .toBodilessEntity())
                            .then()
                            .onErrorResume(error -> redis.delete(codeKey, cooldownKey, attemptKey(userId))
                                    .then(Mono.error(error)));
                });
    }

    public Mono<Void> verifyCode(String userId, String email, String code) {
        if (code == null || !code.matches("\\d{6}")) {
            return Mono.error(new IllegalArgumentException("Mã xác thực phải gồm 6 chữ số"));
        }
        return redis.opsForValue().get(codeKey(userId)).flatMap(expected -> {
            if (expected == null) {
                return Mono.error(new IllegalStateException("Mã đã hết hạn hoặc chưa được gửi"));
            }
            return redis.opsForValue().increment(attemptKey(userId)).flatMap(attempts
                    -> redis.expire(attemptKey(userId), CODE_TTL).then(Mono.defer(() -> {
                        if (attempts != null && attempts > MAX_ATTEMPTS) {
                            return redis.delete(codeKey(userId), attemptKey(userId))
                                    .then(Mono.error(new IllegalStateException("Bạn đã nhập sai quá số lần cho phép. Hãy gửi mã mới")));
                        }
                        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                                hash(userId, email, code).getBytes(StandardCharsets.UTF_8))) {
                            return Mono.error(new IllegalArgumentException("Mã xác thực không chính xác"));
                        }
                        return Mono.fromCallable(() -> {
                            keycloakUserService.setEmailVerified(userId, true);
                            return true;
                        }).then(redis.opsForValue().set(verifiedKey(userId), email))
                                .then(redis.delete(codeKey(userId), attemptKey(userId)))
                                .then();
                    })));
        }).switchIfEmpty(Mono.error(new IllegalStateException("Mã đã hết hạn hoặc chưa được gửi")));
    }

    public Mono<Boolean> isVerified(String userId, String email) {
        if (email == null || email.isBlank()) {
            return Mono.just(false);
        }
        return redis.opsForValue().get(verifiedKey(userId))
                .map(verifiedEmail -> verifiedEmail.equalsIgnoreCase(email))
                .defaultIfEmpty(false);
    }

    private static String codeKey(String userId) {
        return "gymstore:email-verification:code:" + userId;
    }

    private static String cooldownKey(String userId) {
        return "gymstore:email-verification:cooldown:" + userId;
    }

    private static String attemptKey(String userId) {
        return "gymstore:email-verification:attempts:" + userId;
    }

    private static String verifiedKey(String userId) {
        return "gymstore:email-verification:verified:" + userId;
    }

    private static String hash(String userId, String email, String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((userId + ":" + email.toLowerCase() + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể mã hóa mã xác thực", e);
        }
    }
}
