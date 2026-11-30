package com.gymstore.notification.dto;

import java.time.LocalDateTime;

public record NotificationDto(
    Long id,
    String userId,
    Long orderId,
    String orderNumber,
    String title,
    String message,
    String type,
    boolean read,
    LocalDateTime createdAt
) {}
