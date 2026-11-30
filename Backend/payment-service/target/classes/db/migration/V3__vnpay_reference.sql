ALTER TABLE payments ADD COLUMN gateway_reference VARCHAR(64);
ALTER TABLE payments ADD COLUMN gateway_created_at TIMESTAMP;
CREATE UNIQUE INDEX uq_payment_gateway_reference ON payments(gateway_reference);
