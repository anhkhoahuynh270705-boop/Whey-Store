package com.gymstore.payment.service.impl;

import com.gymstore.common.dto.payment.request.ProcessPaymentRequest;
import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.payment.entity.Payment;
import com.gymstore.payment.enums.PaymentStatus;
import com.gymstore.payment.mapper.PaymentMapper;
import com.gymstore.payment.repository.PaymentRepository;
import com.gymstore.payment.service.IPaymentService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Set;

@Service
@Transactional
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentServiceImpl implements IPaymentService {

    PaymentRepository paymentRepository;
    PaymentMapper paymentMapper;
    IdempotencyExecutor idempotency;

    @Override
    public PaymentResult process(ProcessPaymentRequest req) {
        if (!Set.of("COD", "VNPAY", "BANK_TRANSFER").contains(req.paymentMethod())) {
            throw new ConflictException("Phương thức thanh toán không được hỗ trợ");
        }
        idempotency.execute("payment", req.orderId(), req, PaymentResult.class, () -> {
            Payment payment = paymentRepository.findByOrderId(req.orderId()).orElseGet(() -> {
                Payment created = paymentMapper.toEntity(req);
                created.setStatus(PaymentStatus.PENDING);
                created.setProviderResponse("PENDING");
                return paymentRepository.saveAndFlush(created);
            });
            if (payment.getAmount().compareTo(req.amount()) != 0
                    || !payment.getPaymentMethod().equals(req.paymentMethod())) {
                throw new ConflictException("Nội dung thanh toán không khớp lần trước");
            }
            return paymentMapper.toPaymentResult(payment);
        });
        Payment payment = paymentRepository.findLockedByOrderId(req.orderId()).orElseThrow();
        // Accepted for delivery, but not marked paid in the ledger.
        if ("COD".equals(payment.getPaymentMethod())) {
            return new PaymentResult(String.valueOf(payment.getId()), payment.getOrderId(), true,
                    null, "COD_AWAITING_COLLECTION", payment.getAmount());
        }
        // Missing VNPAY IPN requires reconciliation, never a guessed failure.
        if ("BANK_TRANSFER".equals(payment.getPaymentMethod()) && payment.getStatus() == PaymentStatus.PENDING
                && payment.getCreatedAt().plusHours(24).isBefore(LocalDateTime.now())) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setProviderResponse("EXPIRED");
        }
        return paymentMapper.toPaymentResult(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResult getByOrderId(String orderId) {
        return paymentRepository.findByOrderId(orderId).map(paymentMapper::toPaymentResult)
                .orElseThrow(() -> new ResourceNotFoundException("Payment for order", orderId));
    }
}
