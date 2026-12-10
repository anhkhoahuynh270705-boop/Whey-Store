package com.gymstore.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record BankTransferReviewDto(
        Long orderId,
        String orderNumber,
        String customerName,
        String customerEmail,
        BigDecimal amount,
        String shippingAddress,
        LocalDateTime orderedAt,
        LocalDateTime paymentCreatedAt,
        List<BankTransferReviewItemDto> items) {
}
