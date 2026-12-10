package com.gymstore.payment.service.impl;

import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.payment.entity.Payment;
import com.gymstore.payment.enums.PaymentStatus;
import com.gymstore.payment.mapper.PaymentMapper;
import com.gymstore.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BankTransferConfirmationTest {
    final PaymentRepository repository = mock(PaymentRepository.class);
    final PaymentOrderAccess access = mock(PaymentOrderAccess.class);
    final PaymentServiceImpl service = new PaymentServiceImpl(repository, mock(PaymentMapper.class),
            mock(IdempotencyExecutor.class), access);

    Payment payment(String method) {
        Payment payment = new Payment();
        payment.setOrderId("18");
        payment.setPaymentMethod(method);
        payment.setAmount(new BigDecimal("5750000"));
        payment.setStatus(PaymentStatus.PENDING);
        when(repository.findLockedByOrderId("18")).thenReturn(Optional.of(payment));
        return payment;
    }

    OrderDto order(String status, String amount) {
        return new OrderDto(18L, "GS-18", "owner", status, new BigDecimal(amount), null,
                "BANK_TRANSFER", null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test void staffCanConfirmPendingTransferWithoutCustomerActionAndRepeatIsIdempotent() {
        Payment payment = payment("BANK_TRANSFER");
        when(access.getOrderInternalOrThrow(18L)).thenReturn(order("PENDING", "5750000"));
        service.confirmBankTransfer(18L);
        service.confirmBankTransfer(18L);
        assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
        assertEquals("STAFF_CONFIRMED_VIETQR", payment.getProviderResponse());
        verify(access, times(1)).updateOrderStatusOrThrow(eq(18L), eq("AWAITING_DELIVERY"), anyString());
        verify(access, times(1)).sendPaymentSuccessNotification(eq("owner"), eq(18L), eq("GS-18"),
                eq(new BigDecimal("5750000")), anyString());
    }

    @Test void cannotConfirmOtherPaymentMethod() {
        payment("VNPAY");
        assertThrows(ConflictException.class, () -> service.confirmBankTransfer(18L));
        verifyNoInteractions(access);
    }

    @Test void cannotConfirmCancelledOrderOrMismatchedAmount() {
        Payment payment = payment("BANK_TRANSFER");
        for (OrderDto order : new OrderDto[]{order("CANCELLED", "5750000"), order("PENDING", "100")}) {
            when(access.getOrderInternalOrThrow(18L)).thenReturn(order);
            assertThrows(ConflictException.class, () -> service.confirmBankTransfer(18L));
        }
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(access, never()).updateOrderStatusOrThrow(anyLong(), anyString(), anyString());
    }

    @Test void failedOrderUpdateDoesNotMarkPaymentSuccessful() {
        Payment payment = payment("BANK_TRANSFER");
        when(access.getOrderInternalOrThrow(18L)).thenReturn(order("PENDING", "5750000"));
        doThrow(new IllegalStateException("Order service unavailable")).when(access)
                .updateOrderStatusOrThrow(eq(18L), anyString(), anyString());
        assertThrows(IllegalStateException.class, () -> service.confirmBankTransfer(18L));
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(access, never()).sendPaymentSuccessNotification(anyString(), anyLong(), anyString(), any(), anyString());
    }
}
