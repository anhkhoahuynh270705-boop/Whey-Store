package com.gymstore.report.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymstore.common.event.OrderCancelledEvent;
import com.gymstore.common.event.OrderCompletedEvent;
import com.gymstore.report.service.ReportDataSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Lắng nghe sự kiện đơn hàng từ Kafka để cập nhật read-model báo cáo theo thời
 * gian thực.
 */
@Component
public class OrderReportConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderReportConsumer.class);

    private final ReportDataSyncService syncService;
    private final ObjectMapper objectMapper;

    public OrderReportConsumer(ReportDataSyncService syncService, ObjectMapper objectMapper) {
        this.syncService = syncService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "order.completed", groupId = "report-service")
    public void onOrderCompleted(String payload) {
        try {
            OrderCompletedEvent event = objectMapper.readValue(payload, OrderCompletedEvent.class);
            syncService.upsertFromCompletedEvent(event);
            log.info("[ReportConsumer] Đã cập nhật order_facts cho đơn hoàn tất {}", event.orderId());
        } catch (Exception e) {
            log.error("[ReportConsumer] Lỗi xử lý order.completed: {}", e.getMessage(), e);
        }
    }

    @KafkaListener(topics = "order.cancelled", groupId = "report-service")
    public void onOrderCancelled(String payload) {
        try {
            OrderCancelledEvent event = objectMapper.readValue(payload, OrderCancelledEvent.class);
            syncService.markOrderCancelled(event.orderId());
            log.info("[ReportConsumer] Đã đánh dấu CANCELLED trong order_facts cho đơn {}", event.orderId());
        } catch (Exception e) {
            log.error("[ReportConsumer] Lỗi xử lý order.cancelled: {}", e.getMessage(), e);
        }
    }
}
