package com.gymstore.order.scheduler;

import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import com.gymstore.order.entity.Order;
import com.gymstore.order.repository.OrderRepository;
import com.gymstore.order.service.IOrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
public class OrderExpiryScheduler {

    private final OrderRepository orderRepository;
    private final IOrderService orderService;

    public OrderExpiryScheduler(
            OrderRepository orderRepository,
            IOrderService orderService) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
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

            } catch (Exception ex) {
                log.error("Lỗi khi tự động hủy đơn hàng {}: {}", order.getId(), ex.getMessage());
            }
        }
    }
}
