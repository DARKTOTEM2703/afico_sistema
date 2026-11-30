-- V9__add_performance_indexes.sql
-- Migration: Índices esenciales para optimización
-- Fecha: 2026-02-02

-- PAYMENTS: Índices básicos
CREATE INDEX IF NOT EXISTS idx_payments_loan_date ON payments(loan_id, payment_date DESC);
CREATE INDEX IF NOT EXISTS idx_payments_gps ON payments(collector_latitude, collector_longitude) WHERE collector_latitude IS NOT NULL;

-- LOANS: Índices básicos  
CREATE INDEX IF NOT EXISTS idx_loans_client_status ON loans(client_id, status);
CREATE INDEX IF NOT EXISTS idx_loans_due_date ON loans(due_date) WHERE due_date IS NOT NULL;

-- CLIENTS: Índice de búsqueda
CREATE INDEX IF NOT EXISTS idx_clients_name ON clients(full_name);

-- USERS: Índice por rol
CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);

-- REFRESH_TOKENS: Índices de expiración
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_expires ON refresh_tokens(expires_at);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_valid ON refresh_tokens(user_id, expires_at) WHERE revoked = false;
