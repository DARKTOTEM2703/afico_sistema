-- V11__add_idempotent_payments.sql
-- Tabla para control de idempotencia de pagos

CREATE TABLE IF NOT EXISTS idempotent_payments (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(36) NOT NULL UNIQUE,
    loan_id BIGINT NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    response_data JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_idempotency_key UNIQUE (idempotency_key)
);

CREATE INDEX idx_idempotent_payments_key ON idempotent_payments(idempotency_key);
CREATE INDEX idx_idempotent_payments_loan ON idempotent_payments(loan_id);
