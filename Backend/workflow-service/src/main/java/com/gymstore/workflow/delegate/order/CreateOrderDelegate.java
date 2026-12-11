package com.gymstore.workflow.delegate.order;

import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.workflow.client.OrderClient;
import com.gymstore.workflow.helper.ProcessVariableHelper;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Task: Tạo đơn hàng PENDING. Gọi order-service /internal/orders. Lưu orderId
 * vào process variable để các task sau dùng.
 */
@Component("createOrderDelegate")
public class CreateOrderDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(CreateOrderDelegate.class);

    private final OrderClient orderClient;
    private final ProcessVariableHelper processVariableHelper;

    public CreateOrderDelegate(OrderClient orderClient,
            ProcessVariableHelper processVariableHelper) {
        this.orderClient = orderClient;
        this.processVariableHelper = processVariableHelper;
    }

    @Override
    public void execute(DelegateExecution execution) {
        CreateOrderRequest req = processVariableHelper.toCreateOrderRequest(execution);

        log.info("[CreateOrder] userId={} paymentMethod={}", req.userId(), req.paymentMethod());

        OrderDto order;
        try {
            order = orderClient.create(req);
        } catch (org.springframework.web.client.HttpClientErrorException.BadRequest
                | org.springframework.web.client.HttpClientErrorException.UnprocessableEntity rejected) {
            execution.setVariable("cancelReason", "Order creation rejected; compensate reservation");
            throw new org.camunda.bpm.engine.delegate.BpmnError("ORDER_REJECTED");
        }

        execution.setVariable("orderId", order.id());
        execution.setVariable("orderNumber", order.orderNumber());
        log.info("[CreateOrder] Đã tạo đơn {} (id={})", order.orderNumber(), order.id());
    }
}
