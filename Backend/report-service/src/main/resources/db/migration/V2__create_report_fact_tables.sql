CREATE TABLE IF NOT EXISTS order_facts (
    order_id       VARCHAR(64)    PRIMARY KEY,
    order_number   VARCHAR(64)    NOT NULL,
    user_id        VARCHAR(128)   NOT NULL,
    status         VARCHAR(32)    NOT NULL,
    total_amount   NUMERIC(15, 2) NOT NULL,
    payment_method VARCHAR(32),
    order_date     TIMESTAMP      NOT NULL,
    updated_at     TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS order_item_facts (
    id           BIGSERIAL      PRIMARY KEY,
    order_id     VARCHAR(64)    NOT NULL REFERENCES order_facts (order_id) ON DELETE CASCADE,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(255)   NOT NULL,
    quantity     INTEGER        NOT NULL,
    unit_price   NUMERIC(15, 2) NOT NULL,
    subtotal     NUMERIC(15, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS inventory_snapshot (
    product_id    BIGINT       PRIMARY KEY,
    sku           VARCHAR(128) NOT NULL,
    available_qty INTEGER      NOT NULL DEFAULT 0,
    reserved_qty  INTEGER      NOT NULL DEFAULT 0,
    updated_at    TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_order_facts_status_date ON order_facts (status, order_date);
CREATE INDEX IF NOT EXISTS idx_order_item_facts_order_id ON order_item_facts (order_id);
CREATE INDEX IF NOT EXISTS idx_order_item_facts_product_id ON order_item_facts (product_id);
