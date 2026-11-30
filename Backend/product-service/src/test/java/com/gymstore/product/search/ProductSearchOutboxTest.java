package com.gymstore.product.search;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.assertj.core.api.Assertions.*;

@Testcontainers
class ProductSearchOutboxTest {
    @Container static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16-alpine");
    static ProductSearchOutbox outbox;
    static JdbcTemplate jdbc;
    static TransactionTemplate tx;
    @BeforeAll static void setup() {
        var source = new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword());
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V6__search_outbox.sql")).execute(source);
        jdbc = new JdbcTemplate(source);
        outbox = new ProductSearchOutbox(jdbc);
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
    }
    @Test void rollbackDoesNotLeaveAnIndexChange() {
        tx.executeWithoutResult(s -> { outbox.enqueue(12); s.setRollbackOnly(); });
        assertThat(outbox.pending()).noneMatch(c -> c.productId() == 12);
    }
    @Test void acknowledgingOldRevisionCannotLoseANewerUpdate() {
        tx.executeWithoutResult(s -> outbox.enqueue(13));
        var old = outbox.pending().stream().filter(c -> c.productId() == 13).findFirst().orElseThrow();
        tx.executeWithoutResult(s -> outbox.enqueue(13));
        outbox.acknowledge(old);
        assertThat(outbox.pending()).anyMatch(c -> c.productId() == 13 && c.revision() > old.revision());
    }
    @Test void advisoryLockRequiresTransactionAndFoldingHandlesVietnamese() {
        tx.executeWithoutResult(s -> assertThat(outbox.tryLock()).isTrue());
        assertThat(jdbc.queryForObject("SELECT gymstore_search_normalize(?)", String.class, "ĐẠM SỮA"))
                .isEqualTo("dam sua");
    }
}
