package com.gymstore.payment.controller;

import com.gymstore.payment.dto.BankConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import java.io.IOException;
import static org.assertj.core.api.Assertions.assertThat;

class BankConfigurationTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(Config.class)
            .withInitializer(ctx -> {
                try {
                    new YamlPropertySourceLoader().load("payment-application", new ClassPathResource("application.yml"))
                            .forEach(source -> ctx.getEnvironment().getPropertySources().addLast(source));
                } catch (IOException e) { throw new IllegalStateException(e); }
            });

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(BankConfig.class)
    static class Config {}

    @Test void applicationYamlBindsBankAccountUnderCorrectPrefix() {
        context.run(ctx -> {
            assertThat(ctx).hasNotFailed();
            BankConfig bank = ctx.getBean(BankConfig.class);
            assertThat(bank.getName()).isNotBlank();
            assertThat(bank.getAccountNumber()).isNotBlank();
            assertThat(bank.getAccountHolder()).isNotBlank();
            assertThat(bank.getTransferNotePrefix()).isNotBlank();
            assertThat(ctx.getEnvironment().getProperty("notification-service.account-number")).isNull();
        });
    }

    @Test void backendEnvironmentOverridesBankDetails() {
        context.withPropertyValues("BANK_NAME=TestBank", "BANK_ACCOUNT_NUMBER=0123456789",
                "BANK_ACCOUNT_HOLDER=TEST ACCOUNT", "BANK_TRANSFER_NOTE_PREFIX=TEST")
                .run(ctx -> {
                    BankConfig bank = ctx.getBean(BankConfig.class);
                    assertThat(bank.getName()).isEqualTo("TestBank");
                    assertThat(bank.getAccountNumber()).isEqualTo("0123456789");
                    assertThat(bank.getAccountHolder()).isEqualTo("TEST ACCOUNT");
                    assertThat(bank.getTransferNotePrefix()).isEqualTo("TEST");
                });
    }
}
