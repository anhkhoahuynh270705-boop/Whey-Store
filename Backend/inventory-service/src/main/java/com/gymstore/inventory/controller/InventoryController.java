package com.gymstore.inventory.controller;

import com.gymstore.inventory.dto.request.CreateInventoryItemRequest;
import com.gymstore.inventory.dto.response.InventoryItemDto;
import com.gymstore.inventory.dto.response.StockAvailabilityDto;
import com.gymstore.inventory.service.IInventoryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import lombok.AccessLevel;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
@FieldDefaults(level =  AccessLevel.PRIVATE, makeFinal = true)
public class InventoryController {

    IInventoryService inventoryService;

    @GetMapping("/{productId}/availability")
    public ResponseEntity<StockAvailabilityDto> availability(
            @PathVariable Long productId) {
        var item = inventoryService.getByProductId(productId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new StockAvailabilityDto(item.availableQty()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ResponseEntity<List<InventoryItemDto>> list() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(inventoryService.list());
    }

    @GetMapping("/{productId}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public InventoryItemDto getByProductId(@PathVariable Long productId) {
        return inventoryService.getByProductId(productId);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryItemDto createItem(@Valid @RequestBody CreateInventoryItemRequest req) {
        return inventoryService.createItem(req);
    }

    /** Nhập thêm hàng: cộng delta vào available. */
    @PostMapping("/{productId}/add")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public InventoryItemDto addStock(@PathVariable Long productId, @RequestParam int delta) {
        return inventoryService.addStock(productId, delta);
    }

}
