package com.gymstore.workflow.service.impl;

import com.gymstore.common.dto.order.response.CheckoutResponse;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ForbiddenException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.workflow.service.IPurchaseProcessService;

import org.camunda.bpm.engine.HistoryService;
import org.camunda.bpm.engine.RuntimeService;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Service
public class PurchaseProcessServiceImpl implements IPurchaseProcessService {

    private static final String PROCESS_DEF_KEY = "purchase-product-process";

    private final RuntimeService runtimeService;
    private final HistoryService historyService;
    private final IdempotencyExecutor idempotency;

    public PurchaseProcessServiceImpl(RuntimeService runtimeService,
            HistoryService historyService,
            IdempotencyExecutor idempotency) {
        this.runtimeService = runtimeService;
        this.historyService = historyService;
        this.idempotency = idempotency;
    }

    @Override
    public CheckoutResponse start(Map<String, Object> variables) {
        String key = (String) variables.get("idempotencyKey");
        if (key == null
                || !key.matches("v2:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            throw new ConflictException("Yêu cầu checkout cũ không còn hợp lệ. Kiểm tra đơn hàng trước khi đặt lại.");
        }
        String userId = (String) variables.get("userId");
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Missing userId");
        }
        Map<String, Object> payload = new HashMap<>(variables);
        payload.remove("idempotencyKey");
        Map<String, Object> requestIdentity = new HashMap<>(payload);
        requestIdentity.remove("email");
        requestIdentity.remove("fullName");
        return idempotency.execute("checkout:" + userId, key, requestIdentity, CheckoutResponse.class, () -> {
            var instance = runtimeService.startProcessInstanceByKey(PROCESS_DEF_KEY, key, payload);
            return new CheckoutResponse(null, null, instance.getProcessInstanceId(), "Đơn hàng đang được xử lý");
        });
    }

    @Override
    public CheckoutResponse recover(String key, String userId) {
        return idempotency.findResult("checkout:" + userId, key, CheckoutResponse.class)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Chưa ghi nhận yêu cầu. Vui lòng thử lại với thông tin ban đầu."));
    }

    @Override
    public Map<String, Object> getStatus(String processInstanceId, String userId) {
        var process = historyService.createHistoricProcessInstanceQuery().processInstanceId(processInstanceId)
                .singleResult();
        if (process == null) {
            throw new ResourceNotFoundException("Quy trình", processInstanceId);
        }
        Map<String, Object> variables = new HashMap<>();
        historyService.createHistoricVariableInstanceQuery().processInstanceId(processInstanceId).list()
                .forEach(v -> variables.put(v.getName(), v.getValue()));
        if (userId == null || !Objects.equals(userId, variables.get("userId"))) {
            throw new ForbiddenException("Bạn không có quyền xem quy trình này");
        }
        boolean active = process.getEndTime() == null;
        boolean incident = active
                && runtimeService.createIncidentQuery().processInstanceId(processInstanceId).count() > 0;
        boolean completed = Boolean.TRUE.equals(variables.get("checkoutCompleted"));
        Map<String, Object> result = new HashMap<>();
        result.put("processInstanceId", processInstanceId);
        result.put("sagaStatus", incident ? "NEEDS_ATTENTION" : variables.get("sagaStatus"));
        result.put("sagaStep", variables.get("sagaStep"));
        result.put("sagaId", variables.get("sagaId"));
        boolean waitingPayment = active && Boolean.TRUE.equals(variables.get("paymentPending"));
        result.put("status", incident ? "NEEDS_ATTENTION" : waitingPayment ? "WAITING_PAYMENT"
                : active ? "ACTIVE" : completed ? "COMPLETED" : "FAILED");
        result.put("paymentMethod", variables.get("paymentMethod"));
        result.put("orderId", variables.get("orderId"));
        result.put("message", variables.getOrDefault("cancelReason", active ? "Đơn hàng đang được xử lý"
                : completed ? "Đặt hàng thành công" : "Không thể hoàn tất đơn hàng"));
        return result;
    }
}
