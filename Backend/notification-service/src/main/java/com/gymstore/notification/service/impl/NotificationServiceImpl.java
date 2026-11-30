package com.gymstore.notification.service.impl;

import com.gymstore.notification.dto.CreateNotificationRequest;
import com.gymstore.notification.dto.NotificationDto;
import com.gymstore.notification.entity.InAppNotification;
import com.gymstore.notification.repository.InAppNotificationRepository;
import com.gymstore.notification.service.INotificationService;
import com.gymstore.notification.websocket.NotificationWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements INotificationService {

    private final InAppNotificationRepository repository;
    private final NotificationWebSocketHandler webSocketHandler;

    @Override
    @Transactional(readOnly = true)
    public List<NotificationDto> getUserNotifications(String userId, int page, int size) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, size))
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadCount(String userId) {
        return repository.countByUserIdAndReadFalse(userId);
    }

    @Override
    @Transactional
    public void markAsRead(Long id, String userId) {
        repository.findById(id).ifPresent(n -> {
            if (userId.equals(n.getUserId())) {
                n.setRead(true);
                repository.save(n);
            }
        });
    }

    @Override
    @Transactional
    public void markAllAsRead(String userId) {
        repository.markAllAsRead(userId);
    }

    @Override
    @Transactional
    public NotificationDto createAndPush(CreateNotificationRequest request) {
        InAppNotification entity = InAppNotification.builder()
                .userId(request.userId())
                .orderId(request.orderId())
                .orderNumber(request.orderNumber())
                .title(request.title())
                .message(request.message())
                .type(request.type() != null ? request.type() : "INFO")
                .read(false)
                .build();
        entity = repository.save(entity);
        NotificationDto dto = toDto(entity);

        webSocketHandler.sendToUser(request.userId(), dto);
        log.info("Created in-app notification & pushed to user {}: {}", request.userId(), request.title());

        return dto;
    }

    private NotificationDto toDto(InAppNotification n) {
        return new NotificationDto(
                n.getId(),
                n.getUserId(),
                n.getOrderId(),
                n.getOrderNumber(),
                n.getTitle(),
                n.getMessage(),
                n.getType(),
                n.isRead(),
                n.getCreatedAt()
        );
    }
}
