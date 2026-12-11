package com.gymstore.workflow.delegate.payment;

import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.workflow.client.PaymentClient;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component("processPaymentDelegate")
public class ProcessPaymentDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(ProcessPaymentDelegate.class);

    private final PaymentClient paymentClient;
    private final com.gymstore.workflow.client.OrderClient orderClient;

    public ProcessPaymentDelegate(PaymentClient paymentClient, com.gymstore.workflow.client.OrderClient orderClient) {
        this.paymentClient = paymentClient;
        this.orderClient = orderClient;
    }

    @Override
    public void execute(DelegateExecution execution) {
        Long orderId = (Long) execution.getVariable("orderId");
        BigDecimal totalAmount = (BigDecimal) execution.getVariable("totalAmount");
        String paymentMethod = (String) execution.getVariable("paymentMethod");
        Boolean forceFailure = (Boolean) execution.getVariableLocal("forcePaymentFailure");

        log.info("[ProcessPayment] orderId={} method={}", orderId, paymentMethod);

        PaymentResult result = paymentClient.process(
                String.valueOf(orderId), totalAmount, paymentMethod,
                Boolean.TRUE.equals(forceFailure));

        var order = orderClient.get(orderId);
        if ("CANCELLED".equals(order.status())) {
            if (result.success() && !"COD".equals(paymentMethod)) {
                throw new IllegalStateException("RECONCILIATION_REQUIRED: cancelled order has received payment " + orderId);
            }
            execution.setVariable("paymentSuccess", false);
            execution.setVariable("paymentPending", false);
            execution.setVariable("cancelReason", "Order cancelled; release reserved stock");
            return;
        }

        if (result.success() && ("PENDING".equals(order.status()) || "PAYMENT_FAILED".equals(order.status()))) {
            orderClient.updateStatus(orderId, "AWAITING_DELIVERY", "Saga accepted payment/delivery");
        }

        execution.setVariable("paymentSuccess", result.success());
        execution.setVariable("paymentPending", !result.success());
        execution.setVariable("transactionId", result.transactionId());
        log.info("[ProcessPayment] orderId={} success={}", orderId, result.success());
    }
}
