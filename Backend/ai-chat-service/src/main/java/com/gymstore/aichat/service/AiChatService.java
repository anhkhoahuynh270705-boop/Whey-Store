package com.gymstore.aichat.service;

import com.gymstore.aichat.dto.request.ChatRequestDto;
import com.gymstore.aichat.dto.response.ChatHistoryDto;
import com.gymstore.aichat.dto.response.ChatResponseDto;

import java.util.UUID;

public interface AiChatService {
    ChatResponseDto send(ChatRequestDto request);
    ChatHistoryDto history(UUID sessionId);
    void delete(UUID sessionId);
}
