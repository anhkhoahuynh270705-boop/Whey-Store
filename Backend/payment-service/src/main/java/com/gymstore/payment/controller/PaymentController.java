package com.gymstore.payment.controller;

import com.gymstore.common.dto.payment.response.BankInfoResponse;
import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.payment.dto.BankConfig;
import com.gymstore.payment.service.IPaymentService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentController {

    IPaymentService paymentService;
    BankConfig bankConfig;

    /** Trạng thái thanh toán của đơn hàng. */
    @GetMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN','CUSTOMER')")
    public PaymentResult getByOrderId(@PathVariable String orderId) {
        return paymentService.getByOrderId(orderId);
    }

    @GetMapping("/bank-info")
    @PreAuthorize("isAuthenticated()")
    public BankInfoResponse getBankInfo(
            @RequestParam String orderNumber,
            @RequestParam BigDecimal amount) {

        String content = bankConfig.getTransferNotePrefix() + " " + orderNumber;

        return new BankInfoResponse(
                bankConfig.getName(),
                bankConfig.getAccountNumber(),
                bankConfig.getAccountHolder(),
                amount,
                content
        );
    }
}
