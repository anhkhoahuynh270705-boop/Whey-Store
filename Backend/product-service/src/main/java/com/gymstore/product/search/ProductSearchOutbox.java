package com.gymstore.product.search;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ProductSearchOutbox {
    private final JdbcTemplate jdbc;
    public record Change(long productId, long revision) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(long productId) {
        jdbc.update("""
                INSERT INTO product_search_outbox(product_id) VALUES (?)
                ON CONFLICT (product_id) DO UPDATE
                SET revision = nextval('product_search_revision'), created_at = now()
                """, productId);
    }

    public List<Change> pending() {
        return jdbc.query("SELECT product_id, revision FROM product_search_outbox ORDER BY product_id LIMIT 100",
                (rs, row) -> new Change(rs.getLong(1), rs.getLong(2)));
    }

    public boolean hasPending() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM product_search_outbox)", Boolean.class));
    }

    public void acknowledge(Change change) {
        // An update committed during indexing must remain queued.
        jdbc.update("DELETE FROM product_search_outbox WHERE product_id = ? AND revision = ?",
                change.productId(), change.revision());
    }

    public boolean tryLock() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(724192301)", Boolean.class));
    }
}
