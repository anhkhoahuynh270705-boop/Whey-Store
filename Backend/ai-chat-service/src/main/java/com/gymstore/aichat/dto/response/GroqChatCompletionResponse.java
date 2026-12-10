package com.gymstore.aichat.dto.response;

import java.util.List;

public record GroqChatCompletionResponse(List<GroqChatChoice> choices) {}
