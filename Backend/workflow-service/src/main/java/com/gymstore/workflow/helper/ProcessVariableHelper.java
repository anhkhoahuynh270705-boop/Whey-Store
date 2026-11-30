package com.gymstore.workflow.helper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymstore.common.dto.order.request.CheckoutItem;
import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.workflow.dto.ProcessVariables;
import com.gymstore.workflow.dto.StartProcessRequest;
import com.gymstore.workflow.mapper.ProcessVariableMapper;

import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.AccessLevel;

@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ProcessVariableHelper {

    public static final String KEY_USER_ID = "userId";
    public static final String KEY_CART_ID = "cartId";
    public static final String KEY_ORDER_ID = "orderId";
    public static final String KEY_ORDER_NUMBER = "orderNumber";
    public static final String KEY_PROCESS_ID = "processInstanceId";
    public static final String KEY_PAYMENT_METHOD = "paymentMethod";
    public static final String KEY_TOTAL_AMOUNT = "totalAmount";
    public static final String KEY_ITEMS = "items";
    public static final String KEY_SHIPPING = "shippingAddress";
    public static final String KEY_EMAIL = "email";
    public static final String KEY_FULL_NAME = "fullName";
    public static final String KEY_CANCEL_REASON = "cancelReason";
    public static final String KEY_IDEMPOTENCY_KEY = "idempotencyKey";

    ProcessVariableMapper mapper;
    ObjectMapper objectMapper;

    public Map<String, Object> toStartVariables(StartProcessRequest request) {
        ProcessVariables variables = mapper.toProcessVariables(request);
        Map<String, Object> result = new HashMap<>();
        result.put(KEY_USER_ID, variables.userId());
        result.put(KEY_CART_ID, variables.cartId());
        result.put(KEY_PAYMENT_METHOD, variables.paymentMethod());
        result.put(KEY_SHIPPING, variables.shippingAddress());
        // Keep the complete checkout input in the fingerprint, including phone/name/note.
        result.put("shippingAddressDetail", objectMapper.convertValue(request.shippingAddressDetail(), Map.class));
        result.put(KEY_EMAIL, variables.email());
        result.put(KEY_FULL_NAME, variables.fullName());
        result.put(KEY_ITEMS, toSerializableItems(variables.items()));
        result.put(KEY_IDEMPOTENCY_KEY, request.idempotencyKey());
        return result;
    }

    public CreateOrderRequest toCreateOrderRequest(DelegateExecution execution) {
        Object amount = execution.getVariable(KEY_TOTAL_AMOUNT);
        BigDecimal totalAmount = amount instanceof BigDecimal decimal
                ? decimal
                : amount == null ? null : new BigDecimal(String.valueOf(amount));

        ProcessVariables variables = new ProcessVariables(
                getString(execution, KEY_USER_ID),
                getString(execution, KEY_CART_ID),
                getString(execution, KEY_PAYMENT_METHOD),
                getString(execution, KEY_SHIPPING),
                getString(execution, KEY_EMAIL),
                getString(execution, KEY_FULL_NAME),
                resolveItems(execution),
                totalAmount);

        return mapper.toCreateOrderRequest(variables, execution.getProcessInstanceId(), objectMapper.convertValue(
                execution.getVariable("shippingAddressDetail"), com.gymstore.common.dto.order.request.ShippingAddressRequest.class));
    }

    public String getString(DelegateExecution execution, String key) {
        return getString(execution.getVariables(), key);
    }

    public String getString(Map<String, Object> variables, String key) {
        Object value = variables.get(key);
        return value == null ? null : String.valueOf(value);
    }

    public Long getLong(Map<String, Object> variables, String key) {
        Object value = variables.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public List<CheckoutItem> resolveItems(DelegateExecution execution) {
        Object raw = execution.getVariable(KEY_ITEMS);
        if (!(raw instanceof List<?> items)) {
            return null;
        }
        if (items.isEmpty()) {
            return List.of();
        }

        Object firstItem = items.get(0);
        if (firstItem instanceof CheckoutItem) {
            return items.stream().map(CheckoutItem.class::cast).collect(Collectors.toList());
        }
        if (firstItem instanceof Map<?, ?>) {
            return items.stream()
                    .map(item -> objectMapper.convertValue(item, CheckoutItem.class))
                    .collect(Collectors.toList());
        }
        return null;
    }

    public List<Map<String, Object>> toSerializableItems(List<CheckoutItem> items) {
        if (items == null) {
            return null;
        }

        return items.stream()
                .map(item -> {
                    Map<String, Object> value = new LinkedHashMap<>();
                    value.put("productId", item.productId());
                    value.put("productName", item.productName());
                    value.put("quantity", item.quantity());
                    value.put("unitPrice", item.unitPrice());
                    return value;
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
