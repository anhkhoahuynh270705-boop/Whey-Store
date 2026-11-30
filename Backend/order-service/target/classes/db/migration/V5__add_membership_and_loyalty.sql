CREATE TABLE IF NOT EXISTS user_memberships (
    user_id         VARCHAR(255) PRIMARY KEY,
    points          INTEGER      NOT NULL DEFAULT 0,
    lifetime_points INTEGER      NOT NULL DEFAULT 0,
    tier            VARCHAR(32)  NOT NULL DEFAULT 'BRONZE',
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS membership_point_logs (
    id           BIGSERIAL    PRIMARY KEY,
    user_id      VARCHAR(255) NOT NULL,
    order_id     BIGINT       NOT NULL UNIQUE,
    order_number VARCHAR(64),
    points_delta INTEGER      NOT NULL,
    reason       VARCHAR(255),
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_membership_point_logs_user ON membership_point_logs (user_id);

ALTER TABLE orders ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(14, 0) NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS points_earned INTEGER NOT NULL DEFAULT 0;
