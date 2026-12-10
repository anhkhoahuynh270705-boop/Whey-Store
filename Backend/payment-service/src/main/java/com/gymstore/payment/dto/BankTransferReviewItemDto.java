package com.gymstore.payment.dto;

import java.math.BigDecimal;

public record BankTransferReviewItemDto(
        String productName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal) {
}
