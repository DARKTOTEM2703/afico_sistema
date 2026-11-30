-- V12: Alinea el esquema con las entidades JPA de préstamos (IDs numéricos).


-- Préstamos: datos que el dominio conserva y hoy no se guardan
ALTER TABLE loans ADD COLUMN IF NOT EXISTS number_of_installments INTEGER;
ALTER TABLE loans ADD COLUMN IF NOT EXISTS previous_loan_id BIGINT REFERENCES loans(id);

-- El refinanciamiento deja el préstamo anterior en ROLLED_OVER
ALTER TABLE loans DROP CONSTRAINT IF EXISTS loans_status_check;
ALTER TABLE loans ADD CONSTRAINT loans_status_check
    CHECK (status IN ('PENDING', 'ACTIVE', 'PAID', 'OVERDUE', 'DEFAULTED', 'CANCELLED', 'ROLLED_OVER'));

-- Cronograma de amortización: desglose capital/interés y fecha de pago
ALTER TABLE payment_schedules ADD COLUMN IF NOT EXISTS principal_amount DECIMAL(15, 2);
ALTER TABLE payment_schedules ADD COLUMN IF NOT EXISTS interest_amount DECIMAL(15, 2);
ALTER TABLE payment_schedules ADD COLUMN IF NOT EXISTS payment_date DATE;

-- Códigos legibles generados por secuencia (los datos existentes usan LOAN001, PAY001, ...)
CREATE SEQUENCE IF NOT EXISTS loan_code_seq START 1000;
CREATE SEQUENCE IF NOT EXISTS payment_code_seq START 1000;

-- Códigos legibles: la base los genera (las entidades JPA no los envían)
CREATE SEQUENCE IF NOT EXISTS client_code_seq START 1000;
ALTER TABLE loans    ALTER COLUMN loan_code    SET DEFAULT ('LOAN' || nextval('loan_code_seq')::text);
ALTER TABLE payments ALTER COLUMN payment_code SET DEFAULT ('PAY'  || nextval('payment_code_seq')::text);
ALTER TABLE clients  ALTER COLUMN client_code  SET DEFAULT ('CLI'  || nextval('client_code_seq')::text);

-- Clientes: campos que usa el dominio y no existían
ALTER TABLE clients ADD COLUMN IF NOT EXISTS magic_link_token UUID;
ALTER TABLE clients ADD COLUMN IF NOT EXISTS ine_photo_url VARCHAR(255);
ALTER TABLE clients ADD COLUMN IF NOT EXISTS photo_url VARCHAR(255);
CREATE INDEX IF NOT EXISTS idx_clients_magic_link_token ON clients(magic_link_token);

-- Pagos automaticos (pasarela) no tienen cobrador; V13 exige collector_id solo para pagos de cobrador
ALTER TABLE payments ALTER COLUMN collector_id DROP NOT NULL;
