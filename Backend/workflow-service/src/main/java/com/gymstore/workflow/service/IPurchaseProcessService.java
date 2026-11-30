package com.gymstore.workflow.service;

import com.gymstore.common.dto.order.response.CheckoutResponse;

import java.util.Map;

public interface IPurchaseProcessService {

    CheckoutResponse recover(String key, String userId);

    CheckoutResponse start(Map<String, Object> variables);

    Map<String, Object> getStatus(String processInstanceId, String userId);
}
