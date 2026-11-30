package com.gymstore.cart.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;

import com.gymstore.cart.dto.response.InventoryStockDto;
import com.gymstore.cart.exception.BusinessException;
import com.gymstore.cart.exception.code.CartErrorCode;

@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(RestClient inventoryRestClient) {
        this.restClient = inventoryRestClient;
    }

    public Integer findAvailableQty(Long productId) {
        try {
            InventoryStockDto dto = restClient.get()
                    .uri("/api/inventory/{id}/availability", productId)
                    .retrieve()
                    .body(InventoryStockDto.class);
            return dto == null ? null : dto.availableQty();
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public int requireAvailableQty(Long productId) {
        Integer availableQty = findAvailableQty(productId);
        if (availableQty == null) {
            throw new BusinessException(CartErrorCode.INVENTORY_SERVICE_UNAVAILABLE);
        }
        return availableQty;
    }

}
