package com.gymstore.order.dto.request;

import com.gymstore.common.dto.order.request.CheckoutItem;
import com.gymstore.common.dto.order.request.ShippingAddressRequest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

import jakarta.validation.Valid;

public record CheckoutRequest(
        @NotBlank
        String cartId,
        @NotNull
        @Valid
        ShippingAddressRequest shippingAddress,
        @NotBlank
        String paymentMethod,
        @NotEmpty
        List<@Valid CheckoutItem> items
        ) {}
