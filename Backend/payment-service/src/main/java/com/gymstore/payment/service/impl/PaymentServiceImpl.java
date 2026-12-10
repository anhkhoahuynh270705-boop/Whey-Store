package com.gymstore.payment.service.impl;

import com.gymstore.common.dto.payment.request.ProcessPaymentRequest;
import com.gymstore.common.dto.payment.response.PaymentResult;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.payment.entity.Payment;
import com.gymstore.payment.enums.PaymentStatus;
import com.gymstore.payment.dto.BankTransferReviewDto;
import com.gymstore.payment.dto.BankTransferReviewItemDto;
import com.gymstore.payment.mapper.PaymentMapper;
import com.gymstore.payment.repository.PaymentRepository;
import com.gymstore.payment.service.IPaymentService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@Transactional
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentServiceImpl implements IPaymentService {

    PaymentRepository paymentRepository;
    PaymentMapper paymentMapper;
    IdempotencyExecutor idempotency;
    PaymentOrderAccess orderAccess;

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

    @Override
    @Transactional(readOnly = true)
    public List<BankTransferReviewDto> getPendingBankTransfers() {
        return paymentRepository
                .findByPaymentMethodAndStatusOrderByCreatedAtAsc("BANK_TRANSFER", PaymentStatus.PENDING)
                .stream()
                .map(payment -> {
                    try {
                        var order = orderAccess.getOrderInternalOrThrow(Long.valueOf(payment.getOrderId()));
                        if (order == null || !"BANK_TRANSFER".equals(order.paymentMethod())
                                || !"PENDING".equals(order.status())) {
                            return null;
                        }
                        var items = order.items() == null ? List.<BankTransferReviewItemDto>of()
                                : order.items().stream()
                                        .map(item -> new BankTransferReviewItemDto(
                                                item.productName(), item.quantity(), item.unitPrice(), item.subtotal()))
                                        .toList();
                        return new BankTransferReviewDto(order.id(), order.orderNumber(), order.userFullName(),
                                order.userEmail(), payment.getAmount(), order.shippingAddress(), order.createdAt(),
                                payment.getCreatedAt(), items);
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Override
    public PaymentResult confirmBankTransfer(Long orderId) {
        Payment payment = paymentRepository.findLockedByOrderId(String.valueOf(orderId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment for order", orderId));
        if (!"BANK_TRANSFER".equals(payment.getPaymentMethod())) {
            throw new ConflictException("Đơn hàng không sử dụng thanh toán VietQR/chuyển khoản");
        }
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return paymentMapper.toPaymentResult(payment);
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("Thanh toán này không còn ở trạng thái chờ đối soát");
        }
        var order = orderAccess.getOrderInternalOrThrow(orderId);
        if (order == null || !"BANK_TRANSFER".equals(order.paymentMethod())
                || (!"PENDING".equals(order.status()) && !"AWAITING_DELIVERY".equals(order.status()))) {
            throw new ConflictException("Đơn hàng không còn chờ xác nhận chuyển khoản");
        }
        if (order.totalAmount() == null || payment.getAmount().compareTo(order.totalAmount()) != 0) {
            throw new ConflictException("Số tiền thanh toán không khớp với đơn hàng");
        }

        if ("PENDING".equals(order.status())) {
            orderAccess.updateOrderStatusOrThrow(orderId, "AWAITING_DELIVERY",
                    "Nhân viên đã đối soát và xác nhận thanh toán VietQR/chuyển khoản");
        }
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setProviderResponse("STAFF_CONFIRMED_VIETQR");
        orderAccess.sendPaymentSuccessNotification(order.userId(), orderId, order.orderNumber(), payment.getAmount(),
                "VietQR/chuyển khoản");
        return paymentMapper.toPaymentResult(payment);
    }

    @Override
    public PaymentResult rejectBankTransfer(Long orderId, String reason) {
        String cleanReason = reason == null ? "" : reason.trim();
        if (cleanReason.isBlank() || cleanReason.length() > 500) {
            throw new ConflictException("Nhập lý do từ chối tối đa 500 ký tự");
        }
        Payment payment = paymentRepository.findLockedByOrderId(String.valueOf(orderId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment for order", orderId));
        if (!"BANK_TRANSFER".equals(payment.getPaymentMethod()) || payment.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("Thanh toán không còn chờ đối soát");
        }
        var order = orderAccess.getOrderInternalOrThrow(orderId);
        if (order == null || !"BANK_TRANSFER".equals(order.paymentMethod()) || !"PENDING".equals(order.status())) {
            throw new ConflictException("Đơn hàng không còn chờ xác nhận chuyển khoản");
        }
        orderAccess.updateOrderStatusOrThrow(orderId, "PAYMENT_FAILED",
                "Thanh toán VietQR bị từ chối: " + cleanReason);
        payment.setStatus(PaymentStatus.FAILED);
        payment.setProviderResponse("STAFF_REJECTED_VIETQR: " + cleanReason);
        orderAccess.sendBankTransferRejectedNotification(order.userId(), orderId, order.orderNumber(), cleanReason);
        return paymentMapper.toPaymentResult(payment);
    }

    @Override
    public PaymentResult retryBankTransfer(Long orderId) {
        var order = orderAccess.ownedOrder(orderId);
        Payment payment = paymentRepository.findLockedByOrderId(String.valueOf(orderId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment for order", orderId));
        if (!"BANK_TRANSFER".equals(order.paymentMethod()) || !"BANK_TRANSFER".equals(payment.getPaymentMethod())) {
            throw new ConflictException("Đơn hàng không sử dụng VietQR/chuyển khoản");
        }
        if ("PENDING".equals(order.status()) && payment.getStatus() == PaymentStatus.PENDING) {
            return paymentMapper.toPaymentResult(payment);
        }
        if (!"PAYMENT_FAILED".equals(order.status()) || payment.getStatus() != PaymentStatus.FAILED) {
            throw new ConflictException("Đơn hàng không ở trạng thái có thể thanh toán lại");
        }
        if (order.totalAmount() == null || payment.getAmount().compareTo(order.totalAmount()) != 0) {
            throw new ConflictException("Số tiền thanh toán không khớp với đơn hàng");
        }

        payment.setStatus(PaymentStatus.PENDING);
        payment.setProviderResponse("PENDING_BANK_TRANSFER_RETRY");
        orderAccess.updateOrderStatusOrThrow(orderId, "PENDING",
                "Khách hàng mở lại phiên thanh toán VietQR sau khi thanh toán trước bị từ chối");
        return paymentMapper.toPaymentResult(payment);
    }
}
