package com.gymstore.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BankTransferRejectionRequest(
        @NotBlank @Size(max = 500) String reason) {
}
