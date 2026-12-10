CREATE TABLE branches (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(24) NOT NULL,
    name VARCHAR(120) NOT NULL,
    address VARCHAR(500) NOT NULL,
    phone VARCHAR(32) NOT NULL,
    manager_name VARCHAR(120),
    email VARCHAR(160),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    updated_at TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT uk_branches_code UNIQUE (code)
);

CREATE INDEX idx_branches_active_name ON branches (is_active, name);
