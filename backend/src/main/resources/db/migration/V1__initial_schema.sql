/*
 * ==========================================
 * MIGRATION V1: Esquema Inicial Afico Core
 * ARQUITECTURA: Hexagonal
 * DB: PostgreSQL 15+
 * ==========================================
 */

-- 1. Habilitar extensión para UUIDs
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. Tabla de Usuarios (Admin y Cobradores)
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL, -- Values: ADMIN, COBRADOR
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_users_username ON users(username);

-- 3. Tabla de Clientes
CREATE TABLE clients (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    address TEXT NOT NULL,
    
    -- Auditoría de Ubicación (RF-01)
    geo_lat DECIMAL(10,8),
    geo_lng DECIMAL(10,8),
    
    ine_photo_url TEXT,
    
    -- Acceso sin contraseña (RF-07)
    magic_link_token UUID DEFAULT uuid_generate_v4(),
    
    status VARCHAR(20) DEFAULT 'ACTIVE', -- ACTIVE, BAD_RISK, ARCHIVED
    created_by UUID,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    version INT DEFAULT 0,
    
    CONSTRAINT fk_clients_user FOREIGN KEY (created_by) REFERENCES users(id)
);

CREATE INDEX idx_clients_phone ON clients(phone);
CREATE INDEX idx_clients_magic_link_token ON clients(magic_link_token);
CREATE INDEX idx_clients_status ON clients(status);

COMMENT ON COLUMN clients.phone IS 'Identificador principal para Bot WhatsApp';
COMMENT ON COLUMN clients.geo_lat IS 'Latitud fija de la casa';
COMMENT ON COLUMN clients.geo_lng IS 'Longitud fija de la casa';
COMMENT ON COLUMN clients.ine_photo_url IS 'Almacenado en S3 / DigitalOcean Spaces';
COMMENT ON COLUMN clients.magic_link_token IS 'Token único para acceso web directo (RF-07)';
COMMENT ON COLUMN clients.version IS 'Optimistic locking (CE-05)';

-- 4. Tabla de Préstamos
CREATE TABLE loans (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL,
    
    -- Datos Financieros
    principal_amount DECIMAL(12,2) NOT NULL,
    total_payable_amount DECIMAL(12,2) NOT NULL,
    interest_rate DECIMAL(5,2),
    
    -- Configuración de Tiempo (RN-01)
    frequency VARCHAR(20) NOT NULL, -- DAILY, WEEKLY, MONTHLY
    start_date DATE NOT NULL,
    number_of_installments INT NOT NULL,
    payment_amount_per_installment DECIMAL(10,2) NOT NULL,
    
    -- Refinanciamiento (RN-03)
    previous_loan_id UUID,
    status VARCHAR(20) DEFAULT 'ACTIVE', -- ACTIVE, PAID, REFINANCED, DEFAULTED
    
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    version INT DEFAULT 0,
    
    CONSTRAINT fk_loans_client FOREIGN KEY (client_id) REFERENCES clients(id),
    CONSTRAINT fk_loans_previous_loan FOREIGN KEY (previous_loan_id) REFERENCES loans(id)
);

CREATE INDEX idx_loans_client ON loans(client_id);
CREATE INDEX idx_loans_status ON loans(status);
CREATE INDEX idx_loans_previous_loan ON loans(previous_loan_id);

COMMENT ON COLUMN loans.principal_amount IS 'Dinero real entregado';
COMMENT ON COLUMN loans.total_payable_amount IS 'Dinero a recuperar';
COMMENT ON COLUMN loans.frequency IS 'DAILY (Lunes-Sabado), WEEKLY, MONTHLY (RN-01)';
COMMENT ON COLUMN loans.previous_loan_id IS 'Self-reference para rastrear deuda anterior (RN-03)';
COMMENT ON COLUMN loans.version IS 'Optimistic locking (CE-05)';

-- 5. Tabla de Tabla de Amortización (Calendario)
CREATE TABLE amortization_schedule (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    loan_id UUID NOT NULL,
    
    installment_number INT NOT NULL,
    due_date DATE NOT NULL,
    
    expected_amount DECIMAL(10,2) NOT NULL,
    paid_amount DECIMAL(10,2) DEFAULT 0.00,
    
    -- Semáforo Visual (RN-02)
    status VARCHAR(20) DEFAULT 'PENDING', -- PENDING, PAID, PARTIAL, LATE
    status_color VARCHAR(20) DEFAULT 'GREEN', -- GREEN, YELLOW, RED
    
    last_payment_date TIMESTAMP,
    
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    version INT DEFAULT 0,
    
    CONSTRAINT fk_amortization_loan FOREIGN KEY (loan_id) REFERENCES loans(id) ON DELETE CASCADE,
    CONSTRAINT uq_loan_installment UNIQUE (loan_id, installment_number)
);

CREATE INDEX idx_amortization_loan ON amortization_schedule(loan_id);
CREATE INDEX idx_amortization_due_date ON amortization_schedule(due_date);
CREATE INDEX idx_amortization_status ON amortization_schedule(status);

COMMENT ON COLUMN amortization_schedule.due_date IS 'Excluye domingos automáticamente (RN-01)';
COMMENT ON COLUMN amortization_schedule.status IS 'PENDING, PAID (Verde), PARTIAL (Amarillo), LATE (Rojo)';
COMMENT ON COLUMN amortization_schedule.status_color IS 'RN-02: Verde (on-time), Amarillo (grace period), Rojo (overdue)';
COMMENT ON COLUMN amortization_schedule.version IS 'Optimistic locking (CE-05)';

-- 6. Tabla de Pagos (Transacciones)
CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    loan_id UUID,
    collector_id UUID,
    
    amount DECIMAL(10,2) NOT NULL,
    payment_date TIMESTAMP DEFAULT NOW(),
    
    -- Auditoría GPS (RF-06)
    gps_lat DECIMAL(10,8),
    gps_lng DECIMAL(10,8),
    gps_accuracy DECIMAL(10,2),
    
    -- Sincronización Offline (CE-03, CE-04)
    app_transaction_id UUID NOT NULL UNIQUE,
    is_synced BOOLEAN DEFAULT TRUE,
    
    -- Pasarela Híbrida (RF-08, RF-09)
    payment_method VARCHAR(20) DEFAULT 'CASH', -- CASH, MERCADO_PAGO, STRIPE, OXXO
    external_reference_id VARCHAR(100),
    
    -- Metadatos Flexibles
    metadata JSONB,
    notes TEXT,
    
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    version INT DEFAULT 0,
    
    CONSTRAINT fk_payments_loan FOREIGN KEY (loan_id) REFERENCES loans(id),
    CONSTRAINT fk_payments_collector FOREIGN KEY (collector_id) REFERENCES users(id)
);

CREATE INDEX idx_payments_loan ON payments(loan_id);
CREATE INDEX idx_payments_collector ON payments(collector_id);
CREATE INDEX idx_payments_app_transaction_id ON payments(app_transaction_id);
CREATE INDEX idx_payments_payment_date ON payments(payment_date);
CREATE INDEX idx_payments_is_synced ON payments(is_synced);

COMMENT ON COLUMN payments.collector_id IS 'Si fue en efectivo, lleva ID de cobrador. Si fue digital, puede ser NULL';
COMMENT ON COLUMN payments.gps_lat IS 'Dónde ocurrió el pago realmente (RF-06)';
COMMENT ON COLUMN payments.gps_lng IS 'Longitud del punto de pago (RF-06)';
COMMENT ON COLUMN payments.gps_accuracy IS 'Exactitud del GPS en metros (RF-06)';
COMMENT ON COLUMN payments.app_transaction_id IS 'Idempotency Key generada en el celular (CE-04)';
COMMENT ON COLUMN payments.external_reference_id IS 'ID de transacción de la pasarela para conciliación';
COMMENT ON COLUMN payments.metadata IS 'Ej: { "bank": "BBVA", "card_last4": "4242", "oxxo_ref": "1234..." }';
COMMENT ON COLUMN payments.version IS 'Optimistic locking (CE-05)';

-- 7. Tabla de Auditoría (GDPR + Compliance)
CREATE TABLE audit_log (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    entity_type VARCHAR(50) NOT NULL,
    entity_id UUID NOT NULL,
    action VARCHAR(20) NOT NULL, -- CREATE, UPDATE, DELETE, PAYMENT
    old_values JSONB,
    new_values JSONB,
    performed_by UUID,
    performed_at TIMESTAMP DEFAULT NOW(),
    ip_address VARCHAR(50)
);

CREATE INDEX idx_audit_entity ON audit_log(entity_type, entity_id);
CREATE INDEX idx_audit_performed_at ON audit_log(performed_at);

COMMENT ON TABLE audit_log IS 'GDPR compliance: audit trail for all operations';
COMMENT ON COLUMN audit_log.old_values IS 'Para detectar cambios sensibles (geolocation, phone, etc)';
COMMENT ON COLUMN audit_log.ip_address IS 'Para security monitoring';

-- 8. Triggers para auditoría automática
CREATE OR REPLACE FUNCTION audit_trigger_func() RETURNS TRIGGER AS $audit_trigger$
BEGIN
    IF TG_OP = 'UPDATE' THEN
        INSERT INTO audit_log (entity_type, entity_id, action, old_values, new_values)
        VALUES (TG_TABLE_NAME, NEW.id, 'UPDATE', row_to_json(OLD), row_to_json(NEW));
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' THEN
        INSERT INTO audit_log (entity_type, entity_id, action, old_values)
        VALUES (TG_TABLE_NAME, OLD.id, 'DELETE', row_to_json(OLD));
        RETURN OLD;
    END IF;
    RETURN NULL;
END; $audit_trigger$ LANGUAGE plpgsql;

CREATE TRIGGER audit_trigger_clients AFTER UPDATE OR DELETE ON clients
    FOR EACH ROW EXECUTE FUNCTION audit_trigger_func();

CREATE TRIGGER audit_trigger_loans AFTER UPDATE OR DELETE ON loans
    FOR EACH ROW EXECUTE FUNCTION audit_trigger_func();

CREATE TRIGGER audit_trigger_payments AFTER UPDATE OR DELETE ON payments
    FOR EACH ROW EXECUTE FUNCTION audit_trigger_func();

-- 9. Vista para reportes de cobranza
CREATE VIEW pending_collections AS
SELECT
    c.id as client_id,
    c.full_name,
    c.phone,
    l.id as loan_id,
    l.principal_amount,
    a.installment_number,
    a.due_date,
    a.expected_amount,
    a.paid_amount,
    (a.expected_amount - a.paid_amount) as pending_amount,
    a.status_color,
    CURRENT_DATE - a.due_date as days_overdue
FROM loans l
JOIN clients c ON l.client_id = c.id
JOIN amortization_schedule a ON l.id = a.loan_id
WHERE a.status IN ('PENDING', 'PARTIAL', 'LATE')
  AND l.status = 'ACTIVE'
  AND c.status = 'ACTIVE'
ORDER BY a.due_date ASC;

COMMENT ON VIEW pending_collections IS 'Vista para el dashboard de cobrador (apps/cobrador)';
