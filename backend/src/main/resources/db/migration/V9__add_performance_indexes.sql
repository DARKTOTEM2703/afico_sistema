-- V9__add_performance_indexes.sql
-- Migration: Agregar índices para optimizar performance de consultas frecuentes
-- Fecha: 2026-02-02
-- Descripción: Índices para GPS tracking, búsquedas de pagos, y queries comunes

-- ============================================================================
-- PAYMENTS: Índices para GPS y búsquedas por préstamo
-- ============================================================================

-- Índice compuesto para búsquedas de pagos por préstamo (muy usado en dashboard)
CREATE INDEX IF NOT EXISTS idx_payments_loan_date 
    ON payments(loan_id, payment_date DESC);

-- Índice para GPS coordinates (usado en auditoría de ubicación)
-- Solo indexar pagos con GPS válido
CREATE INDEX IF NOT EXISTS idx_payments_gps 
    ON payments(gps_lat, gps_lng) 
    WHERE gps_lat IS NOT NULL AND gps_lng IS NOT NULL;

-- Índice para búsquedas por método de pago
CREATE INDEX IF NOT EXISTS idx_payments_method 
    ON payments(payment_method);

-- Índice para transacciones no sincronizadas (importante para offline mode)
CREATE INDEX IF NOT EXISTS idx_payments_not_synced 
    ON payments(is_synced) 
    WHERE is_synced = false;

COMMENT ON INDEX idx_payments_loan_date IS 'Optimiza consultas de pagos por préstamo ordenados por fecha';
COMMENT ON INDEX idx_payments_gps IS 'Optimiza búsquedas geográficas de pagos';
COMMENT ON INDEX idx_payments_method IS 'Optimiza reportes por método de pago';
COMMENT ON INDEX idx_payments_not_synced IS 'Optimiza sincronización de pagos offline';

-- ============================================================================
-- LOANS: Índices para búsquedas frecuentes
-- ============================================================================

-- Índice compuesto para préstamos activos por cliente
CREATE INDEX IF NOT EXISTS idx_loans_client_status 
    ON loans(client_id, status);

-- Índice para búsquedas por fecha de inicio (usado en reportes)
CREATE INDEX IF NOT EXISTS idx_loans_start_date 
    ON loans(start_date DESC);

-- Índice para búsquedas por fecha de vencimiento (importante para mora)
CREATE INDEX IF NOT EXISTS idx_loans_end_date 
    ON loans(end_date) 
    WHERE end_date IS NOT NULL;

-- Índice para préstamos refinanciados
CREATE INDEX IF NOT EXISTS idx_loans_previous_loan 
    ON loans(previous_loan_id) 
    WHERE previous_loan_id IS NOT NULL;

COMMENT ON INDEX idx_loans_client_status IS 'Optimiza dashboard de cliente (préstamos activos)';
COMMENT ON INDEX idx_loans_start_date IS 'Optimiza reportes de préstamos por período';
COMMENT ON INDEX idx_loans_end_date IS 'Optimiza cálculo de préstamos vencidos';
COMMENT ON INDEX idx_loans_previous_loan IS 'Optimiza seguimiento de refinanciamientos';

-- ============================================================================
-- AMORTIZATION_SCHEDULES: Índices para calendario de pagos
-- ============================================================================

-- Índice compuesto para cuotas pendientes por préstamo
CREATE INDEX IF NOT EXISTS idx_amortization_loan_status 
    ON amortization_schedules(loan_id, status, due_date);

-- Índice para cuotas vencidas (muy usado en reportes de mora)
CREATE INDEX IF NOT EXISTS idx_amortization_overdue 
    ON amortization_schedules(due_date) 
    WHERE status IN ('PENDING', 'PARTIALLY_PAID') AND due_date < CURRENT_DATE;

-- Índice para número de cuota (usado en búsqueda de cuota específica)
CREATE INDEX IF NOT EXISTS idx_amortization_installment 
    ON amortization_schedules(loan_id, installment_number);

COMMENT ON INDEX idx_amortization_loan_status IS 'Optimiza búsqueda de cuotas pendientes por préstamo';
COMMENT ON INDEX idx_amortization_overdue IS 'Optimiza cálculo de cartera vencida';
COMMENT ON INDEX idx_amortization_installment IS 'Optimiza búsqueda de cuota específica';

-- ============================================================================
-- CLIENTS: Índices para búsquedas de clientes
-- ============================================================================

-- Índice para búsqueda por nombre (usado en búsqueda de clientes)
CREATE INDEX IF NOT EXISTS idx_clients_name 
    ON clients(full_name);

-- Índice para búsqueda por email
CREATE INDEX IF NOT EXISTS idx_clients_email 
    ON clients(email);

-- Índice para búsqueda por teléfono
CREATE INDEX IF NOT EXISTS idx_clients_phone 
    ON clients(phone_number);

-- Índice para clientes activos
CREATE INDEX IF NOT EXISTS idx_clients_status 
    ON clients(status);

COMMENT ON INDEX idx_clients_name IS 'Optimiza búsqueda de clientes por nombre';
COMMENT ON INDEX idx_clients_email IS 'Optimiza login y búsqueda por email';
COMMENT ON INDEX idx_clients_phone IS 'Optimiza búsqueda por teléfono';
COMMENT ON INDEX idx_clients_status IS 'Optimiza filtrado por clientes activos';

-- ============================================================================
-- USERS: Índices para autenticación y búsquedas
-- ============================================================================

-- El índice UNIQUE en email ya existe, pero agregamos uno para búsquedas por rol
CREATE INDEX IF NOT EXISTS idx_users_role 
    ON users(role);

-- Índice para usuarios activos
CREATE INDEX IF NOT EXISTS idx_users_status 
    ON users(status);

-- Índice para último login (útil para reportes de actividad)
CREATE INDEX IF NOT EXISTS idx_users_last_login 
    ON users(last_login DESC NULLS LAST);

COMMENT ON INDEX idx_users_role IS 'Optimiza listado de usuarios por rol';
COMMENT ON INDEX idx_users_status IS 'Optimiza filtrado por usuarios activos';
COMMENT ON INDEX idx_users_last_login IS 'Optimiza reportes de actividad de usuarios';

-- ============================================================================
-- LOGIN_ATTEMPTS: Índices para rate limiting
-- ============================================================================

-- Índice compuesto para verificaciones de rate limit
CREATE INDEX IF NOT EXISTS idx_login_attempts_email_ip 
    ON login_attempts(email, ip_address);

-- Índice para limpiar intentos antiguos
CREATE INDEX IF NOT EXISTS idx_login_attempts_last_attempt 
    ON login_attempts(last_attempt_at);

COMMENT ON INDEX idx_login_attempts_email_ip IS 'Optimiza verificación de rate limiting';
COMMENT ON INDEX idx_login_attempts_last_attempt IS 'Optimiza limpieza de intentos antiguos';

-- ============================================================================
-- REFRESH_TOKENS: Índices para renovación de tokens
-- ============================================================================

-- Índice para búsqueda por user_id (un usuario puede tener múltiples tokens)
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user 
    ON refresh_tokens(user_id);

-- Índice para limpiar tokens expirados
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_expires 
    ON refresh_tokens(expires_at);

-- Índice para verificar si hay tokens válidos (no revocados ni expirados)
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_valid 
    ON refresh_tokens(user_id, expires_at) 
    WHERE revoked = false;

COMMENT ON INDEX idx_refresh_tokens_user IS 'Optimiza búsqueda de tokens por usuario';
COMMENT ON INDEX idx_refresh_tokens_expires IS 'Optimiza limpieza de tokens expirados';
COMMENT ON INDEX idx_refresh_tokens_valid IS 'Optimiza verificación de tokens válidos';

-- ============================================================================
-- STATISTICS: Crear vistas materializadas para dashboards (opcional)
-- ============================================================================

-- Vista materializada para estadísticas de cartera
CREATE MATERIALIZED VIEW IF NOT EXISTS mv_portfolio_stats AS
SELECT 
    COUNT(*) AS total_loans,
    COUNT(*) FILTER (WHERE status = 'ACTIVE') AS active_loans,
    COUNT(*) FILTER (WHERE status = 'PAID') AS paid_loans,
    COUNT(*) FILTER (WHERE status = 'DEFAULTED') AS defaulted_loans,
    SUM(principal_amount) AS total_principal,
    SUM(total_payable_amount) AS total_payable,
    SUM(total_payable_amount) FILTER (WHERE status = 'ACTIVE') AS active_portfolio,
    AVG(interest_rate) AS avg_interest_rate,
    CURRENT_TIMESTAMP AS last_updated
FROM loans;

-- Índice único para la vista materializada
CREATE UNIQUE INDEX IF NOT EXISTS idx_mv_portfolio_stats_refresh 
    ON mv_portfolio_stats(last_updated);

COMMENT ON MATERIALIZED VIEW mv_portfolio_stats IS 'Estadísticas agregadas de la cartera (se actualiza cada hora)';

-- Vista materializada para pagos del mes
CREATE MATERIALIZED VIEW IF NOT EXISTS mv_monthly_payments AS
SELECT 
    DATE_TRUNC('month', payment_date) AS month,
    COUNT(*) AS total_payments,
    SUM(amount) AS total_amount,
    AVG(amount) AS avg_payment,
    COUNT(DISTINCT loan_id) AS unique_loans,
    COUNT(*) FILTER (WHERE payment_method = 'MERCADOPAGO') AS mercadopago_count,
    SUM(amount) FILTER (WHERE payment_method = 'MERCADOPAGO') AS mercadopago_total,
    COUNT(*) FILTER (WHERE gps_lat IS NOT NULL) AS gps_tracked_count,
    CURRENT_TIMESTAMP AS last_updated
FROM payments
WHERE payment_date >= CURRENT_DATE - INTERVAL '12 months'
GROUP BY DATE_TRUNC('month', payment_date);

-- Índice único para la vista materializada
CREATE UNIQUE INDEX IF NOT EXISTS idx_mv_monthly_payments_month 
    ON mv_monthly_payments(month);

COMMENT ON MATERIALIZED VIEW mv_monthly_payments IS 'Pagos agregados por mes (últimos 12 meses)';

-- ============================================================================
-- PERFORMANCE NOTES
-- ============================================================================

-- Para mejorar performance en consultas de texto (nombres, emails):
-- Considerar agregar extensión pg_trgm para búsquedas fuzzy:
-- CREATE EXTENSION IF NOT EXISTS pg_trgm;
-- CREATE INDEX idx_clients_name_trgm ON clients USING gin (full_name gin_trgm_ops);

-- Para actualizar vistas materializadas automáticamente:
-- Crear un job en cron o usar pg_cron extension:
-- REFRESH MATERIALIZED VIEW CONCURRENTLY mv_portfolio_stats;
-- REFRESH MATERIALIZED VIEW CONCURRENTLY mv_monthly_payments;
