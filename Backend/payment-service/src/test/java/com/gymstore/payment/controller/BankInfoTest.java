package com.gymstore.payment.controller;

import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.exception.BusinessException;
import com.gymstore.common.exception.ForbiddenException;
import com.gymstore.payment.dto.BankConfig;
import com.gymstore.payment.service.IPaymentService;
import com.gymstore.payment.service.impl.PaymentOrderAccess;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.gymstore.payment.exception.GlobalExceptionHandler;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BankInfoTest {
    final PaymentOrderAccess access = mock(PaymentOrderAccess.class);
    final BankConfig bank = new BankConfig();
    final PaymentController controller = new PaymentController(mock(IPaymentService.class), bank, access);

    @Test void httpContractAcceptsOrderIdAndIgnoresClientAmount() throws Exception {
        bank.setName("Techcombank"); bank.setAccountNumber("0123456789");
        when(access.ownedOrder(9L)).thenReturn(order("BANK_TRANSFER", "PENDING"));
        MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build()
                .perform(get("/api/payments/bank-info").param("orderId", "9").param("amount", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("amount").value(5750000))
                .andExpect(jsonPath("transferContent").value("GAINOVA GS-123"));
    }

    @Test void missingOrMalformedOrderIdReturns400InsteadOf500() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/api/payments/bank-info"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("message").value("Thiếu tham số bắt buộc: orderId"));
        mvc.perform(get("/api/payments/bank-info").param("orderId", "invalid"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(access);
    }

    OrderDto order(String method, String status) {
        return new OrderDto(9L, "GS-123", "owner", status, new BigDecimal("5750000"), null,
                method, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test void usesAuthoritativeOrderAmountAndReference() {
        bank.setName("Techcombank"); bank.setAccountNumber("0123456789");
        when(access.ownedOrder(9L)).thenReturn(order("BANK_TRANSFER", "PENDING"));
        var result = controller.getBankInfo(9L);
        assertEquals(new BigDecimal("5750000"), result.amount());
        assertEquals("GAINOVA GS-123", result.transferContent());
        assertEquals("0123456789", result.accountNumber());
        verify(access).ownedOrder(9L);
    }
    @Test void rejectsOtherUsers() {
        when(access.ownedOrder(9L)).thenThrow(new ForbiddenException("Forbidden"));
        assertThrows(ForbiddenException.class, () -> controller.getBankInfo(9L));
    }
    @Test void rejectsOtherMethodsAndClosedOrders() {
        for (var order : new OrderDto[]{order("COD", "PENDING"), order("BANK_TRANSFER", "CANCELLED"), order("BANK_TRANSFER", "PAID")}) {
            when(access.ownedOrder(9L)).thenReturn(order);
            assertEquals(409, assertThrows(BusinessException.class, () -> controller.getBankInfo(9L)).getStatus());
        }
    }
    @Test void rejectsMissingBankConfiguration() {
        when(access.ownedOrder(9L)).thenReturn(order("BANK_TRANSFER", "PENDING"));
        assertEquals(503, assertThrows(BusinessException.class, () -> controller.getBankInfo(9L)).getStatus());
    }
}
