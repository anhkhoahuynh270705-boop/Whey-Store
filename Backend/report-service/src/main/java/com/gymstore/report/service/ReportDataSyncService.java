package com.gymstore.report.service;

import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.dto.order.response.OrderItemDto;
import com.gymstore.common.dto.response.PageResponse;
import com.gymstore.common.event.OrderCompletedEvent;
import com.gymstore.common.event.OrderItemEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Đồng bộ dữ liệu read-model (order_facts, order_item_facts, inventory_snapshot)
 * từ Kafka events và REST APIs của order-service / inventory-service để JasperReports truy vấn.
 */
@Service
public class ReportDataSyncService {

    private static final Logger log = LoggerFactory.getLogger(ReportDataSyncService.class);
    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbc;
    private final RestClient restClient;
    private final String orderServiceUrl;
    private final String inventoryServiceUrl;

    public ReportDataSyncService(
            JdbcTemplate jdbc,
            RestClient.Builder restClientBuilder,
            @Value("${order-service.url:http://localhost:8084}") String orderServiceUrl,
            @Value("${inventory-service.url:http://localhost:8082}") String inventoryServiceUrl) {
        this.jdbc = jdbc;
        this.restClient = restClientBuilder.build();
        this.orderServiceUrl = orderServiceUrl;
        this.inventoryServiceUrl = inventoryServiceUrl;
    }

    public record InventorySnapshotRow(Long productId, String sku, int availableQty, int reservedQty) {}

    @Transactional
    public void upsertFromCompletedEvent(OrderCompletedEvent event) {
        LocalDateTime orderDate = event.orderTime() != null
                ? LocalDateTime.ofInstant(event.orderTime(), APP_ZONE)
                : LocalDateTime.now(APP_ZONE);
        upsertOrderRow(
                event.orderId(),
                event.orderNumber(),
                event.userId(),
                "COMPLETED",
                event.totalAmount(),
                event.paymentMethod(),
                orderDate
        );
        if (event.items() != null) {
            jdbc.update("DELETE FROM order_item_facts WHERE order_id = ?", event.orderId());
            for (OrderItemEvent item : event.items()) {
                insertOrderItemRow(event.orderId(), item.productId(), item.productName(),
                        item.quantity(), item.unitPrice(), item.subtotal());
            }
        }
    }

    @Transactional
    public void markOrderCancelled(String orderId) {
        jdbc.update("UPDATE order_facts SET status = 'CANCELLED', updated_at = now() WHERE order_id = ?", orderId);
    }

    @Transactional
    public void syncOrderById(Long orderId, String bearerToken) {
        OrderDto order = restClient.get()
                .uri(orderServiceUrl + "/api/orders/{id}", orderId)
                .headers(h -> applyAuth(h, bearerToken))
                .retrieve()
                .body(OrderDto.class);
        if (order != null) {
            upsertOrderDto(order);
        }
    }

    @Transactional
    public void syncAllOrders(String bearerToken) {
        int page = 0;
        boolean last = false;
        while (!last) {
            int currentPage = page;
            PageResponse<OrderDto> resp = restClient.get()
                    .uri(orderServiceUrl + "/api/orders?all=true&page={page}&size=200", currentPage)
                    .headers(h -> applyAuth(h, bearerToken))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (resp == null || resp.content() == null || resp.content().isEmpty()) {
                break;
            }
            for (OrderDto order : resp.content()) {
                upsertOrderDto(order);
            }
            last = resp.last();
            page++;
        }
    }

    @Transactional
    public void syncInventory(String bearerToken) {
        List<InventorySnapshotRow> items = restClient.get()
                .uri(inventoryServiceUrl + "/api/inventory")
                .headers(h -> applyAuth(h, bearerToken))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        if (items == null) {
            return;
        }
        jdbc.update("DELETE FROM inventory_snapshot");
        for (InventorySnapshotRow item : items) {
            jdbc.update(
                    "INSERT INTO inventory_snapshot (product_id, sku, available_qty, reserved_qty, updated_at) " +
                    "VALUES (?, ?, ?, ?, now())",
                    item.productId(),
                    item.sku() != null ? item.sku() : "",
                    item.availableQty(),
                    item.reservedQty()
            );
        }
        log.debug("Synced {} inventory rows into inventory_snapshot", items.size());
    }

    public void recordHistory(String reportType, String parameters, String format, String generatedBy, int fileSize) {
        jdbc.update(
                "INSERT INTO report_history (report_type, parameters, format, generated_by, file_size) VALUES (?, ?, ?, ?, ?)",
                reportType, parameters, format, generatedBy, fileSize
        );
    }

    private void upsertOrderDto(OrderDto order) {
        String orderId = String.valueOf(order.id());
        LocalDateTime orderDate = order.createdAt() != null ? order.createdAt() : LocalDateTime.now(APP_ZONE);
        upsertOrderRow(
                orderId,
                order.orderNumber(),
                order.userId(),
                order.status(),
                order.totalAmount(),
                order.paymentMethod(),
                orderDate
        );
        jdbc.update("DELETE FROM order_item_facts WHERE order_id = ?", orderId);
        if (order.items() != null) {
            for (OrderItemDto item : order.items()) {
                insertOrderItemRow(orderId, item.productId(), item.productName(),
                        item.quantity(), item.unitPrice(), item.subtotal());
            }
        }
    }

    private void upsertOrderRow(String orderId, String orderNumber, String userId, String status,
                                BigDecimal totalAmount, String paymentMethod, LocalDateTime orderDate) {
        jdbc.update(
                "INSERT INTO order_facts (order_id, order_number, user_id, status, total_amount, payment_method, order_date, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, now()) " +
                "ON CONFLICT (order_id) DO UPDATE SET " +
                "order_number = EXCLUDED.order_number, user_id = EXCLUDED.user_id, status = EXCLUDED.status, " +
                "total_amount = EXCLUDED.total_amount, payment_method = EXCLUDED.payment_method, " +
                "order_date = EXCLUDED.order_date, updated_at = now()",
                orderId, orderNumber, userId, status, totalAmount, paymentMethod, Timestamp.valueOf(orderDate)
        );
    }

    private void insertOrderItemRow(String orderId, Long productId, String productName,
                                    int quantity, BigDecimal unitPrice, BigDecimal subtotal) {
        jdbc.update(
                "INSERT INTO order_item_facts (order_id, product_id, product_name, quantity, unit_price, subtotal) " +
                "VALUES (?, ?, ?, ?, ?, ?)",
                orderId, productId, productName, quantity, unitPrice, subtotal
        );
    }

    private void applyAuth(HttpHeaders headers, String bearerToken) {
        if (bearerToken != null && !bearerToken.isBlank()) {
            headers.setBearerAuth(bearerToken);
        }
    }
}
