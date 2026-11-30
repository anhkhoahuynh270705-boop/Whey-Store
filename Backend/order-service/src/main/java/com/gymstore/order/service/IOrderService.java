package com.gymstore.order.service;

import com.gymstore.common.dto.response.PageResponse;
import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import org.springframework.data.domain.Pageable;

public interface IOrderService {

    PageResponse<OrderDto> listForCurrentUser(Pageable pageable);

    PageResponse<OrderDto> listAll(Pageable pageable);

    OrderDto getOrder(Long id);

    OrderDto getOrderInternal(Long id);

    OrderDto cancelOrder(Long id);

    OrderDto createOrder(CreateOrderRequest req);

    OrderDto updateStatus(Long id, UpdateStatusRequest req);

    void setProcessInstanceId(Long orderId, String processInstanceId);
}
