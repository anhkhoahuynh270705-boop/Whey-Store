package com.gymstore.aichat.dto.response;

import java.util.List;
import java.util.UUID;

public record ChatHistoryDto(UUID sessionId, List<ChatMessageDto> messages) {}
