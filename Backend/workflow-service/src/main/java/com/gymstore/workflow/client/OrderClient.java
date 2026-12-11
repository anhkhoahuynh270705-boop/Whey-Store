package com.gymstore.workflow.client;

import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.dto.order.request.UpdateStatusRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.gymstore.common.http.InternalRestClient;

@Component
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(@Value("${order-service.url:http://localhost:8084}") String url) {
        this.restClient = InternalRestClient.create(url);
    }

    public OrderDto create(CreateOrderRequest req) {
        return restClient.post().uri("/internal/orders").body(req).retrieve().body(OrderDto.class);
    }

    public OrderDto get(Long id) {
        return java.util.Objects.requireNonNull(restClient.get().uri("/internal/orders/{id}", id)
                .retrieve().body(OrderDto.class), "Empty order response");
    }

    public OrderDto updateStatus(Long orderId, String status, String note) {
        return restClient.post().uri("/internal/orders/{id}/status", orderId)
                .body(new UpdateStatusRequest(status, note)).retrieve().body(OrderDto.class);
    }

    public MembershipSummary getMembership(String userId) {
        if (userId == null || userId.isBlank()) {
            return new MembershipSummary("BRONZE", 0);
        }
        try {
            MembershipSummary summary = restClient.get()
                    .uri("/internal/orders/membership/{userId}", userId)
                    .retrieve()
                    .body(MembershipSummary.class);
            return summary != null ? summary : new MembershipSummary("BRONZE", 0);
        } catch (Exception e) {
            return new MembershipSummary("BRONZE", 0);
        }
    }

    public record MembershipSummary(String tier, int discountPercent) {}
}
