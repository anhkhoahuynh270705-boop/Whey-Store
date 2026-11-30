package com.gymstore.common.dto.order.request;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        String userId,
        String userEmail,
        String userFullName,
        String shippingAddress,
        String paymentMethod,
        List<CheckoutItem> items,
        BigDecimal totalAmount,
        @NotBlank @Size(max = 100) String processInstanceId,
        ShippingAddressRequest shippingAddressDetail
) {}
