CREATE TABLE IF NOT EXISTS in_app_notifications (
    id            BIGSERIAL PRIMARY KEY,
    user_id       VARCHAR(255) NOT NULL,
    order_id      BIGINT,
    order_number  VARCHAR(100),
    title         VARCHAR(255) NOT NULL,
    message       TEXT NOT NULL,
    type          VARCHAR(50) NOT NULL DEFAULT 'INFO',
    read          BOOLEAN NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_notification_user_id ON in_app_notifications (user_id);
CREATE INDEX IF NOT EXISTS idx_notification_created_at ON in_app_notifications (created_at DESC);
