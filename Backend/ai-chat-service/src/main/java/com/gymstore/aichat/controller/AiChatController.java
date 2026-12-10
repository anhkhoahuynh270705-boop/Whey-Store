package com.gymstore.aichat.controller;

import com.gymstore.aichat.dto.request.ChatRequestDto;
import com.gymstore.aichat.dto.response.ChatHistoryDto;
import com.gymstore.aichat.dto.response.ChatResponseDto;
import com.gymstore.aichat.service.AiChatService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import lombok.AccessLevel;

@RestController
@RequestMapping("/api/ai/chat")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AiChatController {

    AiChatService aiChatService;

    @PostMapping
    public ChatResponseDto send(@Valid @RequestBody ChatRequestDto request) {
        return aiChatService.send(request);
    }

    @GetMapping("/{sessionId}")
    public ChatHistoryDto history(@PathVariable UUID sessionId) {
        return aiChatService.history(sessionId);
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID sessionId) {
        aiChatService.delete(sessionId);
    }
}
