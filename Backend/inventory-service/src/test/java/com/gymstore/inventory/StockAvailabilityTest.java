package com.gymstore.inventory;

import com.gymstore.inventory.controller.InventoryController;
import com.gymstore.inventory.config.SecurityConfig;
import com.gymstore.inventory.dto.response.InventoryItemDto;
import com.gymstore.inventory.service.IInventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@WebMvcTest(InventoryController.class)
@Import(SecurityConfig.class)
class StockAvailabilityTest {
    @Autowired MockMvc mvc;
    @MockBean IInventoryService service;
    @MockBean JwtDecoder decoder;
    @MockBean com.gymstore.common.idempotency.IdempotencyExecutor idempotency;

    @Test void guestsGetOnlySellableStockAndUpdatesAreNotCached() throws Exception {
        when(service.getByProductId(1L)).thenReturn(
                new InventoryItemDto(9L, 1L, "internal-sku", 12, 3, 1L),
                new InventoryItemDto(9L, 1L, "internal-sku", 2, 13, 2L));
        mvc.perform(get("/api/inventory/1/availability")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("{\"availableQty\":12}", true));
        mvc.perform(get("/api/inventory/1/availability")).andExpect(status().isOk())
                .andExpect(content().json("{\"availableQty\":2}", true));
    }

    @Test void customerStillCannotReadInternalInventory() throws Exception {
        mvc.perform(get("/api/inventory/1").with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/inventory").with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void missingInventoryIsNotReportedAsAvailable() throws Exception {
        when(service.getByProductId(99L)).thenThrow(new com.gymstore.common.exception.ResourceNotFoundException("Inventory", 99));
        mvc.perform(get("/api/inventory/99/availability")).andExpect(status().isNotFound());
    }
}
