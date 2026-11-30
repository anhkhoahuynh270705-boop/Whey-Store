package com.gymstore.common.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymstore.common.exception.ConflictException;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;

class IdempotencyExecutorTest {
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    static JdbcTemplate jdbc;
    static IdempotencyExecutor executor;

    @BeforeAll static void setup() throws Exception {
        postgres.start();
        var dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute(Files.readString(Path.of("../inventory-service/src/main/resources/db/migration/V3__operation_receipts.sql")));
        jdbc.execute("CREATE TABLE effects (id BIGSERIAL PRIMARY KEY)");
        executor = new IdempotencyExecutor(jdbc, new ObjectMapper().findAndRegisterModules(), new DataSourceTransactionManager(dataSource));
    }

    @AfterAll static void close() { postgres.stop(); }
    @BeforeEach void clear() { jdbc.execute("TRUNCATE operation_receipts, effects RESTART IDENTITY"); }

    @Test void concurrentRequestsExecuteExactlyOnceAndReplaySameResponse() throws Exception {
        var pool = Executors.newFixedThreadPool(12);
        var start = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < 12; i++) futures.add(pool.submit(() -> {
                start.await();
                return executor.execute("checkout:user", "key", Map.of("quantity", 2), String.class, () -> {
                    calls.incrementAndGet();
                    jdbc.update("INSERT INTO effects DEFAULT VALUES");
                    return UUID.randomUUID().toString();
                });
            }));
            start.countDown();
            Set<String> responses = new HashSet<>();
            for (var future : futures) responses.add(future.get(20, TimeUnit.SECONDS));
            assertThat(responses).hasSize(1);
            assertThat(calls).hasValue(1);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM effects", Integer.class)).isEqualTo(1);
        } finally { pool.shutdownNow(); }
    }

    @Test void differentPayloadIsRejectedWithoutRunningAction() {
        executor.execute("checkout:user", "key", Map.of("quantity", 2), String.class, () -> "process-1");
        assertThatThrownBy(() -> executor.execute("checkout:user", "key", Map.of("quantity", 3), String.class,
                () -> { throw new AssertionError("must not run"); })).isInstanceOf(ConflictException.class);
    }

    @Test void rollbackRemovesReceiptAndEffectsAndAllowsSafeRetry() {
        assertThatThrownBy(() -> executor.execute("checkout:user", "key", "request", String.class, () -> {
            jdbc.update("INSERT INTO effects DEFAULT VALUES");
            throw new IllegalStateException("crash before commit");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM effects", Integer.class)).isZero();
        assertThat(executor.findResult("checkout:user", "key", String.class)).isEmpty();
        assertThat(executor.execute("checkout:user", "key", "request", String.class, () -> "retried")).isEqualTo("retried");
    }

    @Test void usersHaveIndependentKeyNamespaces() {
        assertThat(executor.execute("checkout:a", "key", "a", String.class, () -> "A")).isEqualTo("A");
        assertThat(executor.execute("checkout:b", "key", "b", String.class, () -> "B")).isEqualTo("B");
        assertThat(executor.findResult("checkout:c", "key", String.class)).isEmpty();
    }

    @Test void fieldOrderingAndDecimalScaleDoNotCauseFalseConflicts() {
        var first = new LinkedHashMap<String, Object>();
        first.put("amount", new BigDecimal("10.00")); first.put("quantity", 2);
        var second = new LinkedHashMap<String, Object>();
        second.put("quantity", 2); second.put("amount", new BigDecimal("10"));
        assertThat(executor.fingerprint(first)).isEqualTo(executor.fingerprint(second));
        assertThat(executor.fingerprint(List.of(1, 2))).isNotEqualTo(executor.fingerprint(List.of(2, 1)));
    }

    @Test void receiptSurvivesNewExecutorAndCanRecoverLostResponse() {
        executor.execute("checkout:a", "key", "request", String.class, () -> "process-1");
        var restored = new IdempotencyExecutor(jdbc, new ObjectMapper(), new DataSourceTransactionManager(jdbc.getDataSource()));
        assertThat(restored.findResult("checkout:a", "key", String.class)).contains("process-1");
        assertThat(restored.execute("checkout:a", "key", "request", String.class, () -> "wrong")).isEqualTo("process-1");
    }
}
