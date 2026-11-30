package com.gymstore.notification.dto;

public record CreateNotificationRequest(
    String userId,
    Long orderId,
    String orderNumber,
    String title,
    String message,
    String type
) {}
