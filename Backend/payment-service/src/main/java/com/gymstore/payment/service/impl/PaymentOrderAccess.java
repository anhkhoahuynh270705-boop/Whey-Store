package com.gymstore.payment.service.impl;

import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.exception.ForbiddenException;
import com.gymstore.common.http.InternalRestClient;
import com.gymstore.common.security.JwtUser;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;

@Component
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentOrderAccess {

    RestClient orders;
    RestClient notifications;

    public PaymentOrderAccess(
            @Value("${order-service.url:http://localhost:8084}") String orderUrl,
            @Value("${notification-service.url:http://localhost:8087}") String notificationUrl) {
        this.orders = InternalRestClient.create(orderUrl);
        this.notifications = InternalRestClient.create(notificationUrl);
    }

    public OrderDto ownedOrder(Long id) {
        var jwt = JwtUser.current()
                .orElseThrow(() -> new ForbiddenException("Vui lòng đăng nhập"));
        var order = orders.get().uri("/api/orders/{id}", id)
                .headers(headers -> headers.setBearerAuth(jwt.getTokenValue()))
                .retrieve().body(OrderDto.class);
        if (order == null) {
            throw new ForbiddenException("Không tìm thấy đơn hàng");
        }
        boolean isOwner = jwt.getSubject() != null && jwt.getSubject().equals(order.userId());
        boolean isStaffOrAdmin = com.gymstore.common.security.JwtUser.isStaffOrAdmin();
        if (!isOwner && !isStaffOrAdmin) {
            throw new ForbiddenException("Bạn không có quyền thanh toán đơn này");
        }
        return order;
    }

    public OrderDto getOrderInternal(Long id) {
        try {
            return orders.get().uri("/internal/orders/{id}", id)
                    .retrieve().body(OrderDto.class);
        } catch (Exception ex) {
            log.error("Failed to get order internal for id={}: {}", id, ex.getMessage());
            return null;
        }
    }

    public OrderDto getOrderInternalOrThrow(Long id) {
        return orders.get().uri("/internal/orders/{id}", id)
                .retrieve().body(OrderDto.class);
    }

    public void updateOrderStatus(Long orderId, String status, String note) {
        try {
            orders.post().uri("/internal/orders/{id}/status", orderId)
                    .body(new UpdateStatusRequest(status, note))
                    .retrieve().toBodilessEntity();
            log.info("Updated orderId={} status to {}", orderId, status);
        } catch (Exception ex) {
            log.error("Failed to update status for orderId={}: {}", orderId, ex.getMessage());
        }
    }

    public void updateOrderStatusOrThrow(Long orderId, String status, String note) {
        orders.post().uri("/internal/orders/{id}/status", orderId)
                .body(new UpdateStatusRequest(status, note))
                .retrieve().toBodilessEntity();
    }

    public void sendPaymentSuccessNotification(String userId, Long orderId,
            String orderNumber, BigDecimal amount) {
        sendPaymentSuccessNotification(userId, orderId, orderNumber, amount, "VNPAY");
    }

    public void sendPaymentSuccessNotification(String userId, Long orderId,
            String orderNumber, BigDecimal amount, String paymentMethod) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        try {
            String displayNumber = orderNumber != null ? orderNumber : String.valueOf(orderId);

            Map<String, Object> body = new HashMap<>();
            body.put("userId", userId);
            body.put("orderId", orderId);
            body.put("orderNumber", displayNumber);
            body.put("title", "Thanh toán thành công #" + displayNumber);
            body.put("message", "Đơn hàng #" + displayNumber + " đã thanh toán thành công "
                    + (amount != null ? amount : 0) + "đ qua " + paymentMethod + ".");
            body.put("type", "PAYMENT_SUCCESS");

            notifications.post().uri("/internal/notifications")
                    .body(body)
                    .retrieve().toBodilessEntity();
            log.info("Sent payment success notification to userId={} for orderId={}", userId, orderId);
        } catch (Exception ex) {
            log.error("Failed to send notification for orderId={}: {}", orderId, ex.getMessage());
        }
    }

    public void sendBankTransferRejectedNotification(String userId, Long orderId,
            String orderNumber, String reason) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        try {
            String displayNumber = orderNumber != null ? orderNumber : String.valueOf(orderId);
            Map<String, Object> body = new HashMap<>();
            body.put("userId", userId);
            body.put("orderId", orderId);
            body.put("orderNumber", displayNumber);
            body.put("title", "Thanh toán đơn hàng cần kiểm tra #" + displayNumber);
            body.put("message", "Thanh toán VietQR cho đơn hàng #" + displayNumber
                    + " chưa được xác nhận. Lý do: " + reason);
            body.put("type", "PAYMENT_FAILED");
            notifications.post().uri("/internal/notifications")
                    .body(body)
                    .retrieve().toBodilessEntity();
        } catch (Exception ex) {
            log.error("Failed to send bank transfer rejection notification for orderId={}: {}",
                    orderId, ex.getMessage());
        }
    }
}
