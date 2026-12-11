package com.gymstore.workflow.saga.controller;

import org.camunda.bpm.engine.ManagementService;
import org.camunda.bpm.engine.RuntimeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import com.gymstore.common.exception.ResourceNotFoundException;

@RestController
@RequestMapping("/api/sagas")
@PreAuthorize("hasRole('ADMIN')")
public class SagaOperationsController {

    private final ManagementService management;
    private final RuntimeService runtime;
    private final org.camunda.bpm.engine.HistoryService history;

    public SagaOperationsController(ManagementService management, RuntimeService runtime, org.camunda.bpm.engine.HistoryService history) {
        this.management = management;
        this.runtime = runtime;
        this.history = history;
    }

    @GetMapping
    public Object list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100 || page > 100000) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        }
        var query = history.createHistoricProcessInstanceQuery().processDefinitionKey("purchase-product-process");
        return Map.of("total", query.count(), "page", page, "size", size,
                "content", query.orderByProcessInstanceStartTime().desc().listPage(page * size, size).stream()
                        .map(p -> Map.of("sagaId", p.getId(), "active", p.getEndTime() == null, "startedAt", p.getStartTime())).toList());
    }

    @GetMapping("/{id}")
    public Object detail(@PathVariable String id) {
        var process = history.createHistoricProcessInstanceQuery().processInstanceId(id)
                .processDefinitionKey("purchase-product-process").singleResult();
        if (process == null) {
            throw new ResourceNotFoundException("Saga", id);
        }
        var result = new java.util.HashMap<String, Object>();
        result.put("sagaId", id);
        result.put("active", process.getEndTime() == null);
        history.createHistoricVariableInstanceQuery().processInstanceId(id).list().stream()
                .filter(v -> java.util.Set.of("sagaStatus", "sagaStep", "orderId", "paymentMethod", "cancelReason").contains(v.getName()))
                .forEach(v -> result.put(v.getName(), v.getValue()));
        result.put("jobs", management.createJobQuery().processInstanceId(id).list().stream().map(j -> {
            var row = new java.util.HashMap<String, Object>();
            row.put("id", j.getId());
            row.put("retries", j.getRetries());
            row.put("error", j.getExceptionMessage());
            return row;
        }).toList());
        if (runtime.createIncidentQuery().processInstanceId(id).count() > 0) {
            result.put("sagaStatus", "NEEDS_ATTENTION");
        }
        return result;
    }

    /**
     * Only retry failed jobs; never replay completed business steps or
     * overwrite payment facts.
     */
    @PostMapping("/{id}/retry")
    public Map<String, Object> retry(@PathVariable String id) {
        if (runtime.createProcessInstanceQuery().processInstanceId(id)
                .processDefinitionKey("purchase-product-process").count() == 0) {
            throw new ResourceNotFoundException("Saga", id);
        }
        var jobs = management.createJobQuery().processInstanceId(id).noRetriesLeft().list();
        for (var job : jobs) {
            management.setJobRetries(job.getId(), 5);
        }
        return Map.of("sagaId", id, "retriedJobs", jobs.size());
    }
}
