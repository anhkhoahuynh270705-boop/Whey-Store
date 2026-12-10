package com.gymstore.bff.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class EmailVerificationServiceContextTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withBean(ReactiveStringRedisTemplate.class, () -> mock(ReactiveStringRedisTemplate.class))
            .withBean(KeycloakUserService.class, () -> mock(KeycloakUserService.class))
            .withUserConfiguration(EmailVerificationService.class);

    @Test
    void startsWithoutAnyStringBeanAndUsesDefaultProperties() {
        context.run(application -> {
            assertThat(application).hasNotFailed().hasSingleBean(EmailVerificationService.class);
            assertThat(application.getBeansOfType(String.class)).isEmpty();
            var service = application.getBean(EmailVerificationService.class);
            assertThat(ReflectionTestUtils.getField(service, "notificationServiceUrl"))
                    .isEqualTo("http://localhost:8087");
            assertThat(ReflectionTestUtils.getField(service, "internalApiKey")).isEqualTo("");
        });
    }

    @Test
    void injectsConfiguredNotificationUrlAndInternalKey() {
        context.withPropertyValues(
                "services.notification=http://notification-service:8087",
                "app.internal-api-key=test-only-key"
        ).run(application -> {
            assertThat(application).hasNotFailed().hasSingleBean(EmailVerificationService.class);
            var service = application.getBean(EmailVerificationService.class);
            assertThat(ReflectionTestUtils.getField(service, "notificationServiceUrl"))
                    .isEqualTo("http://notification-service:8087");
            assertThat(ReflectionTestUtils.getField(service, "internalApiKey")).isEqualTo("test-only-key");
        });
    }
}
