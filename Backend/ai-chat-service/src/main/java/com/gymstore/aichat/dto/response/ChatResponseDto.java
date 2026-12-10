package com.gymstore.aichat.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ChatResponseDto(UUID sessionId, String reply, Instant createdAt) {}
