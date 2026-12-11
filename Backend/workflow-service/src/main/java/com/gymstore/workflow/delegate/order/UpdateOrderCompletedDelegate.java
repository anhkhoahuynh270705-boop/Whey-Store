package com.gymstore.workflow.delegate.order;

import com.gymstore.workflow.client.OrderClient;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Task: Cập nhật đơn thành COMPLETED sau thanh toán thành công.
 */
@Component("updateOrderCompletedDelegate")
public class UpdateOrderCompletedDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(UpdateOrderCompletedDelegate.class);
    private final OrderClient orderClient;

    public UpdateOrderCompletedDelegate(OrderClient orderClient) {
        this.orderClient = orderClient;
    }

    @Override
    public void execute(DelegateExecution execution) {
        Long orderId = (Long) execution.getVariable("orderId");
        String paymentMethod = (String) execution.getVariable("paymentMethod");
        log.info("[UpdateOrderCompleted] orderId={}, paymentMethod={}", orderId, paymentMethod);
        var current = orderClient.get(orderId);
        if ("COMPLETED".equals(current.status()) || "AWAITING_DELIVERY".equals(current.status())) {
            execution.setVariable("checkoutCompleted", true);
            return;
        }

        if ("COD".equalsIgnoreCase(paymentMethod)) {
            orderClient.updateStatus(orderId, "AWAITING_DELIVERY", "Chờ nhận hàng - Thanh toán tiền mặt khi nhận hàng (COD)");
        } else {
            orderClient.updateStatus(orderId, "AWAITING_DELIVERY", "Chờ nhận hàng - Đã xác nhận thanh toán qua " + paymentMethod);
        }
        execution.setVariable("checkoutCompleted", true);
    }
}
