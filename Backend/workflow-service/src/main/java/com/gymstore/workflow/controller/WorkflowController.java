package com.gymstore.workflow.controller;

import com.gymstore.common.dto.order.response.CheckoutResponse;
import com.gymstore.workflow.dto.StartProcessRequest;
import com.gymstore.workflow.helper.ProcessVariableHelper;
import com.gymstore.workflow.service.IPurchaseProcessService;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/internal/workflow")
@RequiredArgsConstructor
public class WorkflowController {

    private final IPurchaseProcessService purchaseProcessService;
    private final ProcessVariableHelper processVariableHelper;

    @PostMapping("/purchase/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CheckoutResponse startPurchase(@Valid @RequestBody StartProcessRequest request) {
        var variables = processVariableHelper.toStartVariables(request);
        return purchaseProcessService.start(variables);
    }

    @GetMapping("/purchase/attempt/{key}")
    public CheckoutResponse recover(@PathVariable String key, @RequestParam String userId) {
        return purchaseProcessService.recover(key, userId);
    }

    @GetMapping("/process/{processInstanceId}")
    public Map<String, Object> getProcessStatus(@PathVariable String processInstanceId, @RequestParam String userId) {
        return purchaseProcessService.getStatus(processInstanceId, userId);
    }
}
