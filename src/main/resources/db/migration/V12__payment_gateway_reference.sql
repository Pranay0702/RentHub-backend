-- Khalti identifies a payment by its own id (pidx) instead of ours
ALTER TABLE payments ADD COLUMN IF NOT EXISTS gateway_reference VARCHAR(100);
CREATE UNIQUE INDEX IF NOT EXISTS uq_payments_gateway_reference
    ON payments(gateway_reference) WHERE gateway_reference IS NOT NULL;

-- Online payments still waiting for a result, read by the settlement job
CREATE INDEX IF NOT EXISTS idx_payments_pending ON payments(created_at) WHERE payment_status = 'PENDING';
