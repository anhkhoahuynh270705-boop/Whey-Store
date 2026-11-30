package com.gymstore.payment.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gymstore.common.dto.payment.request.ProcessPaymentRequest;
import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.payment.service.IPaymentService;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@RestController
@RequestMapping("/internal/payments")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InternalPaymentController {

    IPaymentService paymentService;

    /** Workflow nội bộ gọi để xử lý thanh toán. */
    @PostMapping("/process")
    public PaymentResult process(@Valid @RequestBody ProcessPaymentRequest request) {
        return paymentService.process(request);
    }
}
