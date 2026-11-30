package com.gymstore.order;

import com.gymstore.common.kafka.CommonKafkaProducerConfig;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
@Import({CommonKafkaProducerConfig.class, IdempotencyExecutor.class})
public class OrderServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
