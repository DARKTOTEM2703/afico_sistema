-- V14: alinea el esquema con lo que el código realmente usa. Solo agrega o corrige; no borra datos.

-- 1. Roles: V2 permitía CLIENTE/SECRETARIA, pero la aplicación usa CLIENT/GERENTE/OPERADOR.
--    Sin esto, crear un GERENTE, OPERADOR o CLIENT falla por restricción.
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
UPDATE users SET role = 'CLIENT'   WHERE role = 'CLIENTE';
UPDATE users SET role = 'OPERADOR' WHERE role = 'SECRETARIA';
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('ADMIN', 'GERENTE', 'OPERADOR', 'COBRADOR', 'CLIENT'));
COMMENT ON COLUMN users.role IS 'Valores permitidos: ADMIN, GERENTE, OPERADOR, COBRADOR, CLIENT';

-- 2. Idempotencia de cobros con tarjeta: columnas que la entidad ya esperaba.
ALTER TABLE idempotent_payments ADD COLUMN IF NOT EXISTS mercado_pago_payment_id VARCHAR(100);
ALTER TABLE idempotent_payments ADD COLUMN IF NOT EXISTS response_message TEXT;

-- 3. Pagos: cuánto del monto se aplicó realmente al préstamo (permite reversos exactos y excedentes).
ALTER TABLE payments ADD COLUMN IF NOT EXISTS applied_amount DECIMAL(15, 2);
UPDATE payments SET applied_amount = CASE WHEN status = 'COMPLETED' THEN amount ELSE 0 END
 WHERE applied_amount IS NULL;
COMMENT ON COLUMN payments.applied_amount IS 'Parte del monto aplicada al saldo. Si es menor que amount, la diferencia es un excedente por conciliar.';

-- 4. Clientes: código QR verificable y vigencia del enlace al portal.
ALTER TABLE clients ADD COLUMN IF NOT EXISTS qr_token UUID NOT NULL DEFAULT gen_random_uuid();
CREATE UNIQUE INDEX IF NOT EXISTS uk_clients_qr_token ON clients(qr_token);
ALTER TABLE clients ADD COLUMN IF NOT EXISTS magic_link_expires_at TIMESTAMP;
COMMENT ON COLUMN clients.qr_token IS 'Contenido del QR del cliente; un cobro solo cuenta como verificado si coincide.';
COMMENT ON COLUMN clients.magic_link_expires_at IS 'Vigencia del enlace al portal. NULL = enlace emitido antes de V14, sin vencimiento.';

-- 5. Préstamos: datos derivados que ningún proceso calculaba.
UPDATE loans l SET number_of_installments = GREATEST(1, CEIL(l.total_amount / l.payment_amount)::int)
 WHERE l.number_of_installments IS NULL;

UPDATE loans l SET next_payment_date = COALESCE(
        (SELECT MIN(s.due_date) FROM payment_schedules s WHERE s.loan_id = l.id AND s.status <> 'PAID'),
        l.due_date)
 WHERE l.status = 'ACTIVE' AND l.next_payment_date IS NULL;

COMMENT ON COLUMN loans.next_payment_date IS 'Vencimiento de la primera cuota sin cubrir. La mora vigente se deriva de esta fecha.';
COMMENT ON COLUMN loans.days_overdue IS 'Fotografía al último movimiento. Para la mora vigente usar next_payment_date.';
COMMENT ON COLUMN loans.payment_status IS 'Fotografía al último movimiento. Para la mora vigente usar next_payment_date.';

CREATE INDEX IF NOT EXISTS idx_loans_status_next_payment ON loans(status, next_payment_date);
CREATE INDEX IF NOT EXISTS idx_payments_status_date ON payments(status, payment_date);
