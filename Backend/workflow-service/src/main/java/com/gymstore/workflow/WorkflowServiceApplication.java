package com.gymstore.workflow;

import com.gymstore.common.kafka.CommonKafkaProducerConfig;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({CommonKafkaProducerConfig.class, IdempotencyExecutor.class})
public class WorkflowServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkflowServiceApplication.class, args);
    }
}
