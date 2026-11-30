ALTER TABLE orders
    ADD COLUMN idempotency_key VARCHAR(100);

CREATE UNIQUE INDEX ux_orders_user_idempotency_key
    ON orders (user_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
