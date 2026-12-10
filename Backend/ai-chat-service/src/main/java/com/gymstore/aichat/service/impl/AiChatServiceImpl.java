package com.gymstore.aichat.service.impl;

import com.gymstore.aichat.client.GroqChatClient;
import com.gymstore.aichat.dto.request.ChatRequestDto;
import com.gymstore.aichat.dto.response.ChatHistoryDto;
import com.gymstore.aichat.dto.response.ChatMessageDto;
import com.gymstore.aichat.dto.response.ChatResponseDto;
import com.gymstore.aichat.entity.AiChatMessage;
import com.gymstore.aichat.enums.AiChatRole;
import com.gymstore.aichat.entity.AiChatSession;
import com.gymstore.aichat.repository.AiChatMessageRepository;
import com.gymstore.aichat.repository.AiChatSessionRepository;
import com.gymstore.aichat.service.AiChatService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AiChatServiceImpl implements AiChatService {

    private static final int MODEL_CONTEXT_MESSAGES = 12;
    private static final int HISTORY_MESSAGES = 100;

    AiChatSessionRepository sessionRepository;
    AiChatMessageRepository messageRepository;
    GroqChatClient groqChatClient;

    @Override
    public ChatResponseDto send(ChatRequestDto request) {
        AiChatSession session = request.sessionId() == null
                ? null
                : sessionRepository.findById(request.sessionId()).orElseThrow(()
                        -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện."));

        List<AiChatMessage> recentMessages = session == null
                ? new ArrayList<>()
                : new ArrayList<>(messageRepository.findRecentBySessionId(
                        session.getId(), PageRequest.of(0, MODEL_CONTEXT_MESSAGES - 1)));
        Collections.reverse(recentMessages);

        List<Map<String, String>> conversation = new ArrayList<>();
        for (AiChatMessage message : recentMessages) {
            conversation.add(Map.of(
                    "role", message.getRole().name().toLowerCase(Locale.ROOT),
                    "content", message.getContent()));
        }
        String userMessage = request.message().strip();
        conversation.add(Map.of("role", "user", "content", userMessage));

        String reply = groqChatClient.complete(conversation);

        if (session == null) {
            session = sessionRepository.save(new AiChatSession(UUID.randomUUID()));
        }
        messageRepository.save(new AiChatMessage(session, AiChatRole.USER, userMessage));
        AiChatMessage responseMessage = messageRepository.save(
                new AiChatMessage(session, AiChatRole.ASSISTANT, reply));
        session.touch();
        sessionRepository.save(session);

        return new ChatResponseDto(session.getId(), reply, responseMessage.getCreatedAt());
    }

    @Override
    public ChatHistoryDto history(UUID sessionId) {
        requireSession(sessionId);
        List<AiChatMessage> messages = new ArrayList<>(messageRepository.findRecentBySessionId(
                sessionId, PageRequest.of(0, HISTORY_MESSAGES)));
        Collections.reverse(messages);
        return new ChatHistoryDto(sessionId, messages.stream()
                .map(message -> new ChatMessageDto(
                        message.getRole().name().toLowerCase(Locale.ROOT),
                        message.getContent(),
                        message.getCreatedAt()))
                .toList());
    }

    @Override
    public void delete(UUID sessionId) {
        AiChatSession session = requireSession(sessionId);
        sessionRepository.delete(session);
    }

    private AiChatSession requireSession(UUID sessionId) {
        return sessionRepository.findById(sessionId).orElseThrow(()
                -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện."));
    }
}
