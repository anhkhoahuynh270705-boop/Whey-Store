package com.gymstore.aichat.dto.response;

import java.time.Instant;

public record ChatMessageDto(String role, String content, Instant createdAt) {}
