package com.gymstore.common.dto.payment.response;

import java.math.BigDecimal;

public record BankInfoResponse(
        String bankName,
        String accountNumber,
        String accountHolder,
        BigDecimal amount,
        String transferContent
) {}
