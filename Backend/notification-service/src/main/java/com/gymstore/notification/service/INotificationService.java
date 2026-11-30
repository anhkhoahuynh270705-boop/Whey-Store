package com.gymstore.notification.service;

import com.gymstore.notification.dto.CreateNotificationRequest;
import com.gymstore.notification.dto.NotificationDto;

import java.util.List;

public interface INotificationService {
    List<NotificationDto> getUserNotifications(String userId, int page, int size);
    long getUnreadCount(String userId);
    void markAsRead(Long id, String userId);
    void markAllAsRead(String userId);
    NotificationDto createAndPush(CreateNotificationRequest request);
}
