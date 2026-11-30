package com.gymstore.order.service;

import com.gymstore.common.exception.ForbiddenException;
import com.gymstore.common.exception.ServiceUnavailableException;
import com.gymstore.common.security.JwtUser;
import com.gymstore.common.dto.order.response.CheckoutResponse;
import com.gymstore.order.dto.request.CheckoutRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

@Component
public class WorkflowClient {

    private static final Logger log = LoggerFactory.getLogger(WorkflowClient.class);

    private final RestClient workflowRestClient;

    public WorkflowClient(@Value("${workflow-service.url:http://localhost:8086}") String baseUrl) {
        this.workflowRestClient = com.gymstore.common.http.InternalRestClient.create(baseUrl);
    }

    public CheckoutResponse startPurchaseProcess(CheckoutRequest request, String idempotencyKey) {
        Map<String, Object> body = new HashMap<>();
        body.put("cartId", request.cartId());
        body.put("userId", JwtUser.userId());
        body.put("email", JwtUser.email());
        body.put("fullName", JwtUser.fullName());
        body.put("shippingAddress", request.shippingAddress().toOneLine());
        body.put("shippingAddressDetail", request.shippingAddress());
        body.put("paymentMethod", request.paymentMethod());
        body.put("items", request.items());
        body.put("idempotencyKey", idempotencyKey);

        try {
            return workflowRestClient.post()
                    .uri("/internal/workflow/purchase/start")
                    .body(body)
                    .retrieve()
                    .body(CheckoutResponse.class);
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            throw new com.gymstore.common.exception.BusinessException(ex.getStatusCode().value(),
                    "Yêu cầu checkout không hợp lệ hoặc khóa đã được dùng với nội dung khác");
        } catch (RestClientException ex) {
            log.error("Không thể gọi workflow-service: {}", ex.getMessage());
            throw new ServiceUnavailableException("Không thể khởi động quy trình đặt hàng, vui lòng thử lại");
        }
    }
    public CheckoutResponse recover(String key) {
        try {
            return workflowRestClient.get().uri(builder -> builder.path("/internal/workflow/purchase/attempt/{key}")
                    .queryParam("userId", JwtUser.userId()).build(key)).retrieve().body(CheckoutResponse.class);
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            throw new com.gymstore.common.exception.BusinessException(ex.getStatusCode().value(), "Chưa ghi nhận yêu cầu đặt hàng");
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException("Tạm thời chưa thể kiểm tra yêu cầu đặt hàng");
        }
    }

    public Map<String, Object> getStatus(String processId) {
        try {
            return workflowRestClient.get().uri(builder -> builder.path("/internal/workflow/process/{id}")
                    .queryParam("userId", JwtUser.userId()).build(processId)).retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {});
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            throw new com.gymstore.common.exception.BusinessException(ex.getStatusCode().value(), "Không thể xem trạng thái đơn hàng");
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException("Tạm thời chưa thể kiểm tra trạng thái đơn hàng");
        }
    }
}
