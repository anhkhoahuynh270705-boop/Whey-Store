package com.gymstore.inventory.controller;

import com.gymstore.common.contract.ReserveRequest;
import com.gymstore.common.contract.ReserveResult;
import com.gymstore.common.contract.StockActionRequest;
import com.gymstore.common.contract.StockActionResult;
import com.gymstore.inventory.service.IInventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Internal endpoints called by workflow-service. */
@RestController
@RequestMapping("/internal/inventory")
@RequiredArgsConstructor
public class InternalInventoryController {

    private final IInventoryService inventoryService;

    @PostMapping("/reserve")
    public ReserveResult reserve(@Valid @RequestBody ReserveRequest request) {
        return inventoryService.reserve(request);
    }

    @PostMapping("/commit")
    public StockActionResult commit(@Valid @RequestBody StockActionRequest request) {
        return inventoryService.commit(request);
    }

    @PostMapping("/release")
    public StockActionResult release(@Valid @RequestBody StockActionRequest request) {
        return inventoryService.release(request);
    }
}
