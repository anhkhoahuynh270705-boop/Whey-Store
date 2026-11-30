package com.gymstore.order.controller;

import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.order.dto.response.MembershipDto;
import com.gymstore.order.service.IOrderService;
import com.gymstore.order.service.MembershipService;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal endpoints called by workflow-service.
 */
@RestController
@RequestMapping("/internal/orders")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InternalOrderController {

    IOrderService orderService;
    MembershipService membershipService;

    @GetMapping("/membership/{userId}")
    public MembershipDto getMembership(@PathVariable String userId) {
        return membershipService.getMembership(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto create(@Valid @RequestBody CreateOrderRequest request) {
        return orderService.createOrder(request);
    }

    @PostMapping("/{id}/status")
    public OrderDto updateStatus(@PathVariable Long id, @RequestBody UpdateStatusRequest request) {
        return orderService.updateStatus(id, request);
    }

    @GetMapping("/{id}")
    public OrderDto getById(@PathVariable Long id) {
        return orderService.getOrderInternal(id);
    }
}
