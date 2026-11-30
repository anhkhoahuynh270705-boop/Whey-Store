package com.gymstore.order.mapper;

import com.gymstore.common.event.OrderCancelledEvent;
import com.gymstore.common.event.OrderCompletedEvent;
import com.gymstore.common.event.OrderItemEvent;
import com.gymstore.common.event.ShippingAddressEvent;
import com.gymstore.order.entity.Order;
import com.gymstore.order.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrderEventMapper {

    OrderItemEvent toItemEvent(OrderItem item);

    /**
     * Order entity → OrderCompletedEvent.
     */
    @Mapping(target = "orderId", expression = "java(String.valueOf(order.getId()))")
    @Mapping(target = "email", source = "userEmail")
    @Mapping(target = "fullName", source = "userFullName")
    @Mapping(target = "shippingAddress", expression = "java(toShippingEvent(order))")
    @Mapping(target = "orderTime", expression = "java(java.time.Instant.now())")
    OrderCompletedEvent toCompletedEvent(Order order);

    /**
     * Order entity → OrderCancelledEvent.
     */
    @Mapping(target = "orderId", expression = "java(String.valueOf(order.getId()))")
    @Mapping(target = "email", source = "userEmail")
    @Mapping(target = "fullName", source = "userFullName")
    @Mapping(target = "cancelTime", expression = "java(java.time.Instant.now())")
    OrderCancelledEvent toCancelledEvent(Order order);

    /**
     * Chuyển chuỗi địa chỉ thành ShippingAddressEvent (addressLine only).
     */
    default ShippingAddressEvent toShippingEvent(Order order) {
        if (order.getShippingDetails() != null) {
            try { return new com.fasterxml.jackson.databind.ObjectMapper().readValue(order.getShippingDetails(), ShippingAddressEvent.class); }
            catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException("Invalid stored shipping address", e); }
        }
        return new ShippingAddressEvent(null, null, order.getShippingAddress(), null, null, null, null);
    }
}
