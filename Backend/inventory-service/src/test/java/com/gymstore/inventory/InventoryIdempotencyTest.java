package com.gymstore.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymstore.common.contract.*;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.inventory.entity.InventoryItem;
import com.gymstore.inventory.mapper.InventoryMapperImpl;
import com.gymstore.inventory.repository.InventoryItemRepository;
import com.gymstore.inventory.service.impl.InventoryServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.*;
import org.testcontainers.containers.PostgreSQLContainer;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;

@DataJpaTest(showSql = false, properties = "logging.level.org.hibernate.SQL=WARN")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = InventoryIdempotencyTest.Config.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class InventoryIdempotencyTest {
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    static { postgres.start(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    @Configuration
    @EntityScan(basePackageClasses = InventoryItem.class)
    @EnableJpaRepositories(basePackageClasses = InventoryItemRepository.class)
    @Import({InventoryServiceImpl.class, InventoryMapperImpl.class, IdempotencyExecutor.class})
    static class Config { @Bean ObjectMapper objectMapper() { return new ObjectMapper().findAndRegisterModules(); } }

    @Autowired InventoryServiceImpl service;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach void reset() {
        jdbc.execute("TRUNCATE operation_receipts, stock_movements, stock_reservations, inventory_items RESTART IDENTITY");
        jdbc.update("INSERT INTO inventory_items(product_id, sku, available_qty) VALUES (1, 'A', 10), (2, 'B', 1)");
    }

    @Test void concurrentReserveAndCommitChangeStockOnlyOnce() throws Exception {
        var request = new ReserveRequest("process-1", List.of(new ReserveItem(1L, 2)));
        parallel(() -> service.reserve(request));
        assertStock(1, 8, 2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stock_reservations", Integer.class)).isEqualTo(1);
        parallel(() -> service.commit(new StockActionRequest("process-1")));
        assertStock(1, 8, 0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stock_movements", Integer.class)).isEqualTo(2);
    }

    @Test void concurrentReleaseRefundsOnceAndCannotCommitAfterwards() throws Exception {
        service.reserve(new ReserveRequest("process-1", List.of(new ReserveItem(1L, 2))));
        parallel(() -> service.release(new StockActionRequest("process-1")));
        assertStock(1, 10, 0);
        assertThatThrownBy(() -> service.commit(new StockActionRequest("process-1"))).isInstanceOf(ConflictException.class);
        assertStock(1, 10, 0);
    }

    @Test void commitVersusReleaseHasOnlyOneWinner() throws Exception {
        service.reserve(new ReserveRequest("process-1", List.of(new ReserveItem(1L, 2))));
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var commit = pool.submit(() -> finish(start, true));
            var release = pool.submit(() -> finish(start, false));
            start.countDown();
            assertThat(List.of(commit.get(20, TimeUnit.SECONDS), release.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
            assertThat(jdbc.queryForObject("SELECT reserved_qty FROM inventory_items WHERE product_id=1", Integer.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM stock_movements", Integer.class)).isEqualTo(2);
        } finally { pool.shutdownNow(); }
    }

    private boolean finish(CountDownLatch start, boolean commit) throws InterruptedException {
        start.await();
        try {
            if (commit) service.commit(new StockActionRequest("process-1"));
            else service.release(new StockActionRequest("process-1"));
            return true;
        } catch (ConflictException expected) { return false; }
    }

    @Test void insufficientMultiProductReservationIsAtomicAndReplayable() {
        var request = new ReserveRequest("process-1", List.of(new ReserveItem(1L, 2), new ReserveItem(2L, 2)));
        assertThat(service.reserve(request).success()).isFalse();
        assertStock(1, 10, 0);
        assertStock(2, 1, 0);
        jdbc.update("UPDATE inventory_items SET available_qty=10 WHERE product_id=2");
        assertThat(service.reserve(request).success()).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stock_reservations", Integer.class)).isZero();
    }

    @Test void changedQuantityIsRejectedAndNoStockIsReservedTwice() {
        service.reserve(new ReserveRequest("process-1", List.of(new ReserveItem(1L, 2))));
        assertThatThrownBy(() -> service.reserve(new ReserveRequest("process-1", List.of(new ReserveItem(1L, 3)))))
                .isInstanceOf(ConflictException.class);
        assertStock(1, 8, 2);
    }

    @Test void missingProductRollsBackWholeOperationAndRetryCanSucceed() {
        var request = new ReserveRequest("process-1", List.of(new ReserveItem(1L, 2), new ReserveItem(3L, 1)));
        assertThatThrownBy(() -> service.reserve(request)).isInstanceOf(com.gymstore.common.exception.ResourceNotFoundException.class);
        assertStock(1, 10, 0);
        jdbc.update("INSERT INTO inventory_items(product_id, sku, available_qty) VALUES (3, 'C', 2)");
        assertThat(service.reserve(request).success()).isTrue();
        assertStock(1, 8, 2);
    }

    private void assertStock(long product, int available, int reserved) {
        var row = jdbc.queryForMap("SELECT available_qty, reserved_qty FROM inventory_items WHERE product_id=?", product);
        assertThat(row.get("available_qty")).isEqualTo(available);
        assertThat(row.get("reserved_qty")).isEqualTo(reserved);
    }

    private void parallel(Supplier<?> action) throws Exception {
        var pool = Executors.newFixedThreadPool(8);
        var gate = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i=0; i<8; i++) futures.add(pool.submit(() -> { gate.await(); return action.get(); }));
            gate.countDown();
            for (var future : futures) future.get(20, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
    }
}
