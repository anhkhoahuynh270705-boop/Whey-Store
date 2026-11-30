package com.gymstore.notification.consumer;

import com.gymstore.common.event.OrderCancelledEvent;
import com.gymstore.common.event.OrderCompletedEvent;
import com.gymstore.notification.service.IEmailService;
import com.gymstore.notification.service.OrderInvoicePdfService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.HashMap;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import com.gymstore.notification.service.INotificationService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderEventConsumer {

    static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    IEmailService emailService;
    INotificationService notificationService;
    OrderInvoicePdfService invoicePdfService;

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 2000, multiplier = 2),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = ".dlt"
    )
    @KafkaListener(topics = "order.completed", groupId = "notification-service",
            containerFactory = "orderCompletedFactory")
    public void onOrderCompleted(OrderCompletedEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String messageKey) {
        log.info("Nhận order.completed: orderId={} email={}", event.orderId(), event.email());

        String email = event.email();
        if (email == null || email.isBlank()) {
            log.warn("Không có email cho orderId={}, bỏ qua", event.orderId());
            return;
        }

        Map<String, Object> vars = new HashMap<>();
        vars.put("fullName", event.fullName() != null ? event.fullName() : "Khách hàng");
        vars.put("receiverName", event.shippingAddress() != null && event.shippingAddress().fullName() != null
                ? event.shippingAddress().fullName() : vars.get("fullName"));
        vars.put("orderNumber", event.orderNumber());
        vars.put("items", event.items());
        vars.put("totalAmount", event.totalAmount());
        vars.put("shippingAddress", event.shippingAddress());
        vars.put("paymentMethod", event.paymentMethod());
        vars.put("orderTimeText", event.orderTime() == null ? "Đang cập nhật"
                : DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                        .withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(event.orderTime()) + " (giờ Việt Nam)");

        emailService.sendTemplateEmail(
                messageKey,
                email,
                "GAINOVA - Xác nhận đơn hàng #" + event.orderNumber(),
                "order-confirmation",
                vars,
                event.orderId(), event.userId(),
                "Hoa-don-" + safeFilePart(event.orderNumber()) + ".pdf",
                "application/pdf",
                invoicePdfService.createInvoice(event)
        );

        if (event.userId() != null && !event.userId().isBlank()) {
            try {
                Long oId = null;
                try {
                    oId = Long.parseLong(event.orderId());
                } catch (Exception ignored) {
                }
                notificationService.createAndPush(new com.gymstore.notification.dto.CreateNotificationRequest(
                        event.userId(),
                        oId,
                        event.orderNumber(),
                        "Đơn hàng #" + event.orderNumber() + " thành công",
                        "Đơn hàng của bạn đã được đặt thành công với tổng tiền " + event.totalAmount() + "đ.",
                        "ORDER_COMPLETED"
                ));
            } catch (Exception e) {
                log.error("Failed to push in-app notification for order.completed: {}", e.getMessage());
            }
        }
    }

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 2000, multiplier = 2),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = ".dlt"
    )
    @KafkaListener(topics = "order.cancelled", groupId = "notification-service",
            containerFactory = "orderCancelledFactory")
    public void onOrderCancelled(OrderCancelledEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String messageKey) {
        log.info("Nhận order.cancelled: orderId={}", event.orderId());

        String email = event.email();
        if (email == null || email.isBlank()) {
            return;
        }

        Map<String, Object> vars = Map.of(
                "fullName", event.fullName() != null ? event.fullName() : "Khách hàng",
                "orderNumber", event.orderNumber(),
                "cancelReason", event.cancelReason() != null ? event.cancelReason() : "Không rõ",
                "cancelTime", event.cancelTime(),
                "items", event.items(),
                "totalAmount", event.totalAmount()
        );

        emailService.sendTemplateEmail(
                messageKey + "-cancelled",
                email,
                "GymStore - Đơn hàng #" + event.orderNumber() + " đã bị hủy",
                "order-cancelled",
                vars,
                event.orderId(), event.userId()
        );

        if (event.userId() != null && !event.userId().isBlank()) {
            try {
                Long oId = null;
                try {
                    oId = Long.parseLong(event.orderId());
                } catch (Exception ignored) {
                }
                notificationService.createAndPush(new com.gymstore.notification.dto.CreateNotificationRequest(
                        event.userId(),
                        oId,
                        event.orderNumber(),
                        "Đơn hàng #" + event.orderNumber() + " đã bị hủy",
                        "Đơn hàng của bạn đã bị hủy. Lý do: " + (event.cancelReason() != null ? event.cancelReason() : "Không rõ"),
                        "ORDER_CANCELLED"
                ));
            } catch (Exception e) {
                log.error("Failed to push in-app notification for order.cancelled: {}", e.getMessage());
            }
        }
    }

    @DltHandler
    public void dltHandler(Object event, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.error("DLT message từ topic={}: {}", topic, event);
    }

    private String safeFilePart(String value) {
        return value == null ? "don-hang" : value.replaceAll("[^a-zA-Z0-9._-]", "-");
    }
}
