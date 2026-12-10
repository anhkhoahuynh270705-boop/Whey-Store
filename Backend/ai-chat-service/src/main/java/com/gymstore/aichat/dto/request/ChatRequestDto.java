package com.gymstore.aichat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ChatRequestDto(
        UUID sessionId,
        @NotBlank @Size(max = 1500) String message
) {}
