package com.gymstore.order.kafka;

import com.gymstore.common.event.OrderCancelledEvent;
import com.gymstore.common.event.OrderCompletedEvent;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal=true)
public class OrderEventProducer {
    OrderOutbox outbox;
    public void publishOrderCompleted(OrderCompletedEvent event) {
        outbox.enqueue("order.completed", event.orderId(), event);
    }
    public void publishOrderCancelled(OrderCancelledEvent event) {
        outbox.enqueue("order.cancelled", event.orderId(), event);
    }
}
