package com.gymstore.workflow.saga.listener;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.ExecutionListener;
import org.springframework.stereotype.Component;

@Component("purchaseSagaListener")
public class PurchaseSagaListener implements ExecutionListener {

    @Override
    public void notify(DelegateExecution execution) {
        String step = execution.getCurrentActivityId();
        String state = stateFor(step);
        execution.setVariable("sagaId", execution.getProcessInstanceId());
        execution.setVariable("sagaStep", step);
        execution.setVariable("sagaStatus", state);
    }

    static String stateFor(String step) {
        if ("EndEvent_Success".equals(step)) {
            return "COMPLETED";
        }
        if (step.startsWith("EndEvent_Cancel")) {
            return "COMPENSATED";
        }
        if (step.startsWith("Task_ReleaseStock") || step.startsWith("Task_CancelOrder")) {
            return "COMPENSATING";
        }
        if ("Wait_Payment".equals(step)) {
            return "WAITING_PAYMENT";
        }
        return "RUNNING";
    }
}
