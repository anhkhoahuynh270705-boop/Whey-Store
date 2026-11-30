package com.gymstore.order.scheduler;

import com.gymstore.common.contract.StockActionRequest;
import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import com.gymstore.common.http.InternalRestClient;
import com.gymstore.order.entity.Order;
import com.gymstore.order.repository.OrderRepository;
import com.gymstore.order.service.IOrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
public class OrderExpiryScheduler {

    private final OrderRepository orderRepository;
    private final IOrderService orderService;
    private final RestClient inventoryClient;

    public OrderExpiryScheduler(
            OrderRepository orderRepository,
            IOrderService orderService,
            @Value("${inventory-service.url:http://localhost:8082}") String inventoryUrl) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.inventoryClient = InternalRestClient.create(inventoryUrl);
    }

    @Scheduled(fixedRate = 30000)
    public void cancelExpiredOrders() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(10);
        List<Order> expired = orderRepository.findExpiredUnpaidOrders(threshold);
        if (expired.isEmpty()) {
            return;
        }
        log.info("Tìm thấy {} đơn hàng VNPAY quá 10 phút chưa thanh toán. Đang tự động hủy...", expired.size());
        for (Order order : expired) {
            try {
                log.info("Hủy tự động đơn hàng #{} (status={}, createdAt={})",
                        order.getOrderNumber(), order.getStatus(), order.getCreatedAt());
                orderService.updateStatus(order.getId(),
                        new UpdateStatusRequest("CANCELLED", "Hủy tự động - Quá thời hạn thanh toán 10 phút"));

                if (order.getProcessInstanceId() != null && !order.getProcessInstanceId().isBlank()) {
                    try {
                        inventoryClient.post().uri("/internal/inventory/release")
                                .body(new StockActionRequest(order.getProcessInstanceId()))
                                .retrieve().toBodilessEntity();
                        log.info("Hoàn kho thành công cho processId={}", order.getProcessInstanceId());
                    } catch (Exception ex) {
                        log.warn("Không thể hoàn kho trực tiếp cho processId={}: {}", order.getProcessInstanceId(), ex.getMessage());
                    }
                }
            } catch (Exception ex) {
                log.error("Lỗi khi tự động hủy đơn hàng {}: {}", order.getId(), ex.getMessage());
            }
        }
    }
}
