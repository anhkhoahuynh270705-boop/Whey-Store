package com.gymstore.workflow.delegate.validation;

import com.gymstore.common.dto.order.request.CheckoutItem;
import com.gymstore.workflow.client.OrderClient;
import com.gymstore.workflow.helper.ProcessVariableHelper;
import org.camunda.bpm.engine.delegate.BpmnError;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component("validateOrderDelegate")
public class ValidateOrderDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(ValidateOrderDelegate.class);

    private final ProcessVariableHelper processVariableHelper;
    private final OrderClient orderClient;

    public ValidateOrderDelegate(ProcessVariableHelper processVariableHelper, OrderClient orderClient) {
        this.processVariableHelper = processVariableHelper;
        this.orderClient = orderClient;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String orderId = (String) execution.getVariable("orderId");
        List<CheckoutItem> items = processVariableHelper.resolveItems(execution);
        log.info("[ValidateOrder] processId={} orderId={}", execution.getProcessInstanceId(), orderId);

        if (items == null || items.isEmpty()) {
            log.warn("[ValidateOrder] items rỗng");
            throw new BpmnError("VALIDATION_FAILED", "Đơn hàng không có sản phẩm nào");
        }

        for (CheckoutItem item : items) {
            if (item.unitPrice() == null || item.unitPrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BpmnError("VALIDATION_FAILED", "Giá sản phẩm không hợp lệ: " + item.productName());
            }
            if (item.quantity() <= 0) {
                throw new BpmnError("VALIDATION_FAILED", "Số lượng không hợp lệ: " + item.productName());
            }
        }

        BigDecimal subtotal = items.stream()
                .map(i -> i.unitPrice().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String userId = processVariableHelper.getString(execution, ProcessVariableHelper.KEY_USER_ID);
        var membership = orderClient.getMembership(userId);
        int discountPercent = Math.max(0, Math.min(50, membership.discountPercent()));
        BigDecimal discountAmount = discountPercent > 0
                ? subtotal.multiply(BigDecimal.valueOf(discountPercent)).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                : BigDecimal.ZERO;
        BigDecimal total = subtotal.subtract(discountAmount).max(BigDecimal.ZERO);

        execution.setVariable(ProcessVariableHelper.KEY_ITEMS,
                processVariableHelper.toSerializableItems(items));
        execution.setVariable("discountAmount", discountAmount);
        execution.setVariable("totalAmount", total);
        log.info("[ValidateOrder] Hợp lệ. subtotal={}, tier={} (-{}%), totalAmount={}",
                subtotal, membership.tier(), discountPercent, total);
    }

}
