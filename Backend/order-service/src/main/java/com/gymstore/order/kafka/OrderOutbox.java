package com.gymstore.order.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymstore.common.event.OrderCancelledEvent;
import com.gymstore.common.event.OrderCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.TimeUnit;

@Component
public class OrderOutbox {

    private static final Logger log = LoggerFactory.getLogger(OrderOutbox.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final KafkaTemplate<String, Object> kafka;
    private final TransactionTemplate transactions;

    public OrderOutbox(JdbcTemplate jdbc, ObjectMapper mapper, KafkaTemplate<String, Object> kafka,
            PlatformTransactionManager manager) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.kafka = kafka;
        this.transactions = new TransactionTemplate(manager);
        this.transactions.setTimeout(20);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(String topic, String orderId, Object event) {
        try {
            jdbc.update("INSERT INTO order_outbox(topic, event_key, payload) VALUES (?, ?, ?) ON CONFLICT (topic, event_key) DO NOTHING",
                    topic, orderId, mapper.writeValueAsString(event));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize order event", e);
        }
    }

    @Scheduled(fixedDelayString = "${outbox.poll-delay-ms:1000}")
    public void publishPending() {
        for (int i = 0; i < 20; i++) {
            Boolean found = transactions.execute(status -> publishOne());
            if (!Boolean.TRUE.equals(found)) {
                break;
            }
        }
    }

    private boolean publishOne() {
        var rows = jdbc.queryForList("SELECT id, topic, event_key, payload FROM order_outbox WHERE published_at IS NULL AND next_attempt_at <= CURRENT_TIMESTAMP ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED");
        if (rows.isEmpty()) {
            return false;
        }
        var row = rows.get(0);
        String topic = row.get("topic").toString();
        try {
            Class<?> type = switch (topic) {
                case "order.completed" ->
                    OrderCompletedEvent.class;
                case "order.cancelled" ->
                    OrderCancelledEvent.class;
                default ->
                    throw new IllegalArgumentException("Unknown event topic: " + topic);
            };
            Object event = mapper.readValue(row.get("payload").toString(), type);
            kafka.send(topic, row.get("event_key").toString(), event).get(10, TimeUnit.SECONDS);
            jdbc.update("UPDATE order_outbox SET published_at = CURRENT_TIMESTAMP WHERE id = ?", row.get("id"));
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Order outbox delivery failed for id={}; retained for retry", row.get("id"), e);
            jdbc.update("UPDATE order_outbox SET attempts = attempts + 1, next_attempt_at = CURRENT_TIMESTAMP + INTERVAL '30 seconds' WHERE id = ?", row.get("id"));
        }
        return true;
    }
}
