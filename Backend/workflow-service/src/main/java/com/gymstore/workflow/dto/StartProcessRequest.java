package com.gymstore.workflow.dto;

import com.gymstore.common.dto.order.request.CheckoutItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record StartProcessRequest(
        @NotBlank @Size(max = 100) String userId,
        @NotBlank String cartId,
        @NotBlank String paymentMethod,
        String shippingAddress,
        @jakarta.validation.Valid com.gymstore.common.dto.order.request.ShippingAddressRequest shippingAddressDetail,
        String email,
        String fullName,
        @jakarta.validation.constraints.NotEmpty List<@jakarta.validation.Valid CheckoutItem> items,
        @NotBlank @Size(max = 100) String idempotencyKey
) {}
