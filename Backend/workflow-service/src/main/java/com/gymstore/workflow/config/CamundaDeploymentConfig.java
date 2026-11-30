package com.gymstore.workflow.config;

import lombok.extern.slf4j.Slf4j;
import org.camunda.bpm.engine.ProcessEngine;
import org.camunda.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.camunda.bpm.engine.impl.cfg.ProcessEnginePlugin;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

@Slf4j
@Configuration
public class CamundaDeploymentConfig {

    private static final String PROCESS_KEY = "purchase-product-process";
    private static final String BPMN_PATH = "bpmn/purchase-product-process.bpmn";

    @Bean
    public ProcessEnginePlugin bpmnDeploymentPlugin() {
        return new ProcessEnginePlugin() {

            @Override
            public void preInit(ProcessEngineConfigurationImpl config) {
            }

            @Override
            public void postInit(ProcessEngineConfigurationImpl config) {
            }

            @Override
            public void postProcessEngineBuild(ProcessEngine engine) {
                try {
                    var repo = engine.getRepositoryService();

                    // Compare resource bytes on every startup; existing definitions may be outdated.
                    ClassPathResource resource = new ClassPathResource(BPMN_PATH);
                    if (!resource.exists()) {
                        throw new IllegalStateException("BPMN file not found: " + BPMN_PATH);
                    }

                    try (var stream = resource.getInputStream()) {
                        repo.createDeployment()
                                .name("r-purchase-process")
                                .addInputStream(BPMN_PATH, stream)
                                .enableDuplicateFiltering(true)
                                .deploy();
                    }

                    log.info("[Camunda] Process '{}' deployed successfully from classpath:{}",
                            PROCESS_KEY, BPMN_PATH);

                } catch (IOException e) {
                    throw new IllegalStateException("Cannot read BPMN: " + BPMN_PATH, e);
                } catch (Exception e) {
                    throw new IllegalStateException("Cannot deploy BPMN: " + PROCESS_KEY, e);
                }
            }
        };
    }
}
