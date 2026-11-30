package com.gymstore.workflow.dto;

import com.gymstore.common.dto.order.request.CheckoutItem;

import java.math.BigDecimal;
import java.util.List;

/** Typed view of the workflow variables used by checkout and order creation. */
public record ProcessVariables(
        String userId,
        String cartId,
        String paymentMethod,
        String shippingAddress,
        String email,
        String fullName,
        List<CheckoutItem> items,
        BigDecimal totalAmount
) {}
