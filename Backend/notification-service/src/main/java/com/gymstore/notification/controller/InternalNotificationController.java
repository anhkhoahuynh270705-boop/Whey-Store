package com.gymstore.notification.controller;

import com.gymstore.notification.dto.CreateNotificationRequest;
import com.gymstore.notification.dto.NotificationDto;
import com.gymstore.notification.service.INotificationService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/notifications")
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InternalNotificationController {

    INotificationService notificationService;

    @PostMapping
    public ResponseEntity<NotificationDto> createInternalNotification(
            @Valid @RequestBody CreateNotificationRequest request) {

        log.info("Received internal notification request for user {}: {}",
                request.userId(), request.title());
        NotificationDto created = notificationService.createAndPush(request);
        return ResponseEntity.ok(created);
    }
}
