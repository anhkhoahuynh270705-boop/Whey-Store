package com.gymstore.payment.controller;

import com.gymstore.common.dto.payment.response.BankInfoResponse;
import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.payment.dto.BankConfig;
import com.gymstore.payment.dto.BankTransferRejectionRequest;
import com.gymstore.payment.dto.BankTransferReviewDto;
import com.gymstore.payment.service.IPaymentService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentController {

    IPaymentService paymentService;
    BankConfig bankConfig;
    com.gymstore.payment.service.impl.PaymentOrderAccess orderAccess;

    /** Trạng thái thanh toán của đơn hàng. */
    @GetMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN','CUSTOMER')")
    public PaymentResult getByOrderId(@PathVariable Long orderId) {
        orderAccess.ownedOrder(orderId);
        return paymentService.getByOrderId(String.valueOf(orderId));
    }

    @GetMapping("/staff/bank-transfer/pending")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<BankTransferReviewDto> pendingBankTransfers() {
        return paymentService.getPendingBankTransfers();
    }

    @PatchMapping("/{orderId}/bank-transfer/confirm")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PaymentResult confirmBankTransfer(@PathVariable Long orderId) {
        return paymentService.confirmBankTransfer(orderId);
    }

    @PostMapping("/{orderId}/bank-transfer/reject")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PaymentResult rejectBankTransfer(@PathVariable Long orderId,
            @Valid @RequestBody BankTransferRejectionRequest request) {
        return paymentService.rejectBankTransfer(orderId, request.reason());
    }

    @PostMapping("/{orderId}/bank-transfer/retry")
    @PreAuthorize("hasRole('CUSTOMER')")
    public PaymentResult retryBankTransfer(@PathVariable Long orderId) {
        return paymentService.retryBankTransfer(orderId);
    }

    @GetMapping("/bank-info")
    @PreAuthorize("isAuthenticated()")
    public BankInfoResponse getBankInfo(
            @RequestParam("orderId") Long orderId) {
        var order = orderAccess.ownedOrder(orderId);
        if (!"BANK_TRANSFER".equals(order.paymentMethod()) || !"PENDING".equals(order.status())) {
            throw new com.gymstore.common.exception.BusinessException(409, "Đơn hàng không còn chờ chuyển khoản");
        }
        if (order.totalAmount() == null || order.totalAmount().signum() <= 0
                || bankConfig.getName() == null || bankConfig.getName().isBlank()
                || bankConfig.getAccountNumber() == null || bankConfig.getAccountNumber().isBlank()) {
            throw new com.gymstore.common.exception.BusinessException(503, "Chưa có thông tin chuyển khoản hợp lệ");
        }
        String orderNumber = order.orderNumber();
        BigDecimal amount = order.totalAmount();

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
