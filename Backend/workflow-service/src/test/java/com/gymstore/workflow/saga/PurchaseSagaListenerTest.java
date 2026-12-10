package com.gymstore.workflow.saga;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PurchaseSagaListenerTest {
    @Test void sagaProcessModelIsValid() throws Exception {
        try (var stream = getClass().getResourceAsStream("/bpmn/purchase-product-process.bpmn")) {
            assertNotNull(stream);
            var model = org.camunda.bpm.model.bpmn.Bpmn.readModelFromStream(stream);
            org.camunda.bpm.model.bpmn.Bpmn.validateModel(model);
        }
    }
    @Test void recordsDurableCompensationStateWithProcessIdentity() {
        var execution = mock(DelegateExecution.class);
        when(execution.getProcessInstanceId()).thenReturn("saga-1");
        when(execution.getCurrentActivityId()).thenReturn("Task_ReleaseStock_PayFail");
        new PurchaseSagaListener().notify(execution);
        verify(execution).setVariable("sagaId", "saga-1");
        verify(execution).setVariable("sagaStatus", "COMPENSATING");
    }
    @Test void distinguishesWaitingAndTerminalOutcomes() {
        assertEquals("WAITING_PAYMENT", PurchaseSagaListener.stateFor("Wait_Payment"));
        assertEquals("COMPLETED", PurchaseSagaListener.stateFor("EndEvent_Success"));
        assertEquals("COMPENSATED", PurchaseSagaListener.stateFor("EndEvent_CancelPayFail"));
        assertEquals("RUNNING", PurchaseSagaListener.stateFor("Task_CommitStock"));
    }
}
