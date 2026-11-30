package com.gymstore.notification.controller;

import com.gymstore.notification.service.IEmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/email")
public class InternalEmailController {

    private final IEmailService emailService;

    @Value("${app.internal-api-key:}")
    private String internalApiKey;

    @PostMapping("/verification-code")
    public Map<String, Object> sendVerificationCode(
            @RequestHeader(name = "X-Internal-Api-Key", required = false) String suppliedKey,
            @RequestBody VerificationCodeRequest request) {
        if (internalApiKey.isBlank() || suppliedKey == null
                || !MessageDigest.isEqual(internalApiKey.getBytes(), suppliedKey.getBytes())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Internal request is not authorized");
        }
        if (request.to() == null || request.to().isBlank() || request.code() == null
                || !request.code().matches("\\d{6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid verification email request");
        }
        emailService.sendVerificationCode(request.to(), request.code());
        return Map.of("success", true);
    }

    public record VerificationCodeRequest(String to, String code) {}
}
