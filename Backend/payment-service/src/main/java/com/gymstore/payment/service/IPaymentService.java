package com.gymstore.payment.service;

import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.common.dto.payment.request.ProcessPaymentRequest;

public interface IPaymentService {

    PaymentResult process(ProcessPaymentRequest request);

    PaymentResult getByOrderId(String orderId);
}
