package com.gymstore.order.controller;

import java.util.Map;

import com.gymstore.common.dto.response.PageResponse;
import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import com.gymstore.common.dto.order.response.CheckoutResponse;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.security.JwtUser;
import com.gymstore.order.dto.request.CheckoutRequest;
import com.gymstore.order.dto.response.MembershipDto;
import com.gymstore.order.service.IOrderService;
import com.gymstore.order.service.MembershipService;
import com.gymstore.order.service.WorkflowClient;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@RestController
@RequestMapping("/api/orders")
@Validated
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderController {

    IOrderService orderService;
    WorkflowClient workflowClient;
    MembershipService membershipService;

    @GetMapping("/membership")
    @PreAuthorize("isAuthenticated()")
    public MembershipDto myMembership() {
        return membershipService.getMembership(JwtUser.userId());
    }

    /* Checkout: tạo đơn thông qua workflow-service.*/
    @PostMapping("/checkout")
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CheckoutResponse checkout(@Valid @RequestBody CheckoutRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey) {
        return workflowClient.startPurchaseProcess(request, idempotencyKey);
    }

    @GetMapping("/checkout/process/{processId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String, Object> checkoutStatus(@PathVariable String processId) {
        return workflowClient.getStatus(processId);
    }

    @GetMapping("/checkout/attempt/{key}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CheckoutResponse recoverCheckout(@PathVariable String key) {
        return workflowClient.recover(key);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF','ADMIN') or (hasRole('CUSTOMER') and !#all)")
    public PageResponse<OrderDto> list(
            @RequestParam(required = false, defaultValue = "false") boolean all,
            @PageableDefault(size = 10) Pageable pageable) {
        if (all) {
            return orderService.listAll(pageable);
        }
        return orderService.listForCurrentUser(pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER','STAFF','ADMIN')")
    public OrderDto get(@PathVariable Long id) {
        return orderService.getOrder(id);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('STAFF')")
    public OrderDto updateStatus(@PathVariable Long id, @RequestBody UpdateStatusRequest request) {
        var order = orderService.getOrder(id);
        if ("VNPAY".equals(order.paymentMethod())
                && !("AWAITING_DELIVERY".equals(order.status()) && "COMPLETED".equals(request.status()))) {
            throw new com.gymstore.common.exception.ConflictException(
                    "Đơn VNPAY chỉ được xác nhận thanh toán qua IPN; cần đối soát trước khi hủy.");
        }
        return orderService.updateStatus(id, request);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('CUSTOMER','STAFF','ADMIN')")
    public OrderDto cancel(@PathVariable Long id) {
        return orderService.cancelOrder(id);
    }

}
