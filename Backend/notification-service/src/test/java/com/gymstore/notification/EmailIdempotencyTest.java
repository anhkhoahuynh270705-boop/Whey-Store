package com.gymstore.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.notification.entity.EmailLog;
import com.gymstore.notification.mapper.EmailMapperImpl;
import com.gymstore.notification.repository.EmailLogRepository;
import com.gymstore.notification.service.impl.EmailServiceImpl;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.*;
import org.testcontainers.containers.PostgreSQLContainer;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.IContext;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = EmailIdempotencyTest.Config.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EmailIdempotencyTest {
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    static { postgres.start(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    @Configuration
    @EntityScan(basePackageClasses = EmailLog.class)
    @EnableJpaRepositories(basePackageClasses = EmailLogRepository.class)
    @Import({EmailServiceImpl.class, EmailMapperImpl.class, IdempotencyExecutor.class})
    static class Config { @Bean ObjectMapper objectMapper() { return new ObjectMapper().findAndRegisterModules(); } }
    @Autowired EmailServiceImpl service;
    @Autowired JdbcTemplate jdbc;
    @MockBean JavaMailSender mail;
    @MockBean TemplateEngine templates;

    @BeforeEach void setup() {
        jdbc.execute("TRUNCATE operation_receipts, email_logs");
        when(mail.createMimeMessage()).thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
        when(templates.process(anyString(), any(IContext.class))).thenReturn("<p>Your order</p>");
    }

    private void send() {
        service.sendTemplateEmail("order-1", "customer@example.com", "Order confirmed", "order-confirmation", Map.of(), "order-1", "user-1");
    }

    @Test void concurrentRedeliverySendsOneEmail() throws Exception {
        var pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i=0; i<6; i++) tasks.add(() -> { send(); return true; });
            for (var future : pool.invokeAll(tasks)) assertThat(future.get()).isTrue();
            verify(mail, times(1)).send(any(MimeMessage.class));
            assertThat(jdbc.queryForObject("SELECT count(*) FROM email_logs WHERE status='SENT'", Integer.class)).isEqualTo(1);
        } finally { pool.shutdownNow(); }
    }

    @Test void failedSendDoesNotLeaveASuccessReceipt() {
        doThrow(new MailSendException("connection refused")).doNothing().when(mail).send(any(MimeMessage.class));
        assertThatThrownBy(this::send).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM operation_receipts", Integer.class)).isZero();
        send();
        send();
        verify(mail, times(2)).send(any(MimeMessage.class));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM email_logs WHERE status='SENT'", Integer.class)).isEqualTo(1);
    }
}
