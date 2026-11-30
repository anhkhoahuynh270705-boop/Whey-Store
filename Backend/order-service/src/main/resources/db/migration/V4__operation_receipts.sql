CREATE TABLE operation_receipts (
    scope VARCHAR(255) NOT NULL,
    operation_key VARCHAR(255) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    response_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    PRIMARY KEY (scope, operation_key)
);

ALTER TABLE orders ADD COLUMN user_email VARCHAR(255), ADD COLUMN user_full_name VARCHAR(255);
ALTER TABLE orders ADD COLUMN shipping_details TEXT;
-- Keep the legacy nullable column and its index for audit; new code no longer writes it.

CREATE TABLE order_outbox (
    id BIGSERIAL PRIMARY KEY,
    topic VARCHAR(100) NOT NULL,
    event_key VARCHAR(255) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    UNIQUE (topic, event_key)
);
CREATE INDEX idx_order_outbox_pending ON order_outbox(next_attempt_at, id) WHERE published_at IS NULL;
