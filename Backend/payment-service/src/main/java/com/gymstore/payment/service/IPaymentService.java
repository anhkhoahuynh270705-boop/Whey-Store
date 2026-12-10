package com.gymstore.payment.service;

import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.common.dto.payment.request.ProcessPaymentRequest;
import com.gymstore.payment.dto.BankTransferReviewDto;
import java.util.List;

public interface IPaymentService {

    PaymentResult process(ProcessPaymentRequest request);

    PaymentResult getByOrderId(String orderId);

    List<BankTransferReviewDto> getPendingBankTransfers();

    PaymentResult confirmBankTransfer(Long orderId);

    PaymentResult rejectBankTransfer(Long orderId, String reason);

    PaymentResult retryBankTransfer(Long orderId);
}
