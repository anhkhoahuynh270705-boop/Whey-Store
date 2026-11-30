package com.gymstore.workflow.delegate.event;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Compatibility adapter for older deployed BPMN versions. Order service owns the outbox now. */
@Component("publishOrderCancelledDelegate")
public class PublishOrderCancelledDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        // The preceding order status update atomically enqueued the event.
    }
}
