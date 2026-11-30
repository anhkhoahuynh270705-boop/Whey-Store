CREATE TABLE operation_receipts (
    scope VARCHAR(255) NOT NULL,
    operation_key VARCHAR(255) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    response_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    PRIMARY KEY (scope, operation_key)
);
