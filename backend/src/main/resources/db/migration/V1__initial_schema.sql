/*
 * ==========================================
 * MIGRATION V1: Esquema Inicial Afico Core
 * ARQUITECTURA: Hexagonal
 * DB: PostgreSQL 15+
 * AUTOR: Jafeth Daniel Gamboa Baas
 * ==========================================
 */

-- 1. Habilitar extensión para generación de UUIDs (v4)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ==========================================
-- TABLA: USERS (Admin y Cobradores)
-- ==========================================
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL, -- Enum: ADMIN, COBRADOR
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT NOW()
);

COMMENT ON COLUMN users.role IS 'Valores permitidos: ADMIN, COBRADOR';

-- ==========================================
-- TABLA: CLIENTS (Clientes Finales)
-- ==========================================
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
    
    CONSTRAINT fk_clients_user FOREIGN KEY (created_by) REFERENCES users(id)
);

COMMENT ON COLUMN clients.phone IS 'Identificador principal para Bot WhatsApp';
COMMENT ON COLUMN clients.geo_lat IS 'Latitud fija de la casa del cliente';
COMMENT ON COLUMN clients.ine_photo_url IS 'URL del archivo en S3 / DigitalOcean Spaces';
COMMENT ON COLUMN clients.magic_link_token IS 'Token único para acceso web directo del cliente';

-- ==========================================
-- TABLA: LOANS (Préstamos Cabecera)
-- ==========================================
CREATE TABLE loans (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL,
    
    -- Datos Financieros (Java BigDecimal)
    principal_amount DECIMAL(12,2) NOT NULL,
    total_payable_amount DECIMAL(12,2) NOT NULL,
    interest_rate DECIMAL(5,2),
    
    -- Configuración de Tiempo (RN-01)
    frequency VARCHAR(20) NOT NULL, -- Enum: DAILY, WEEKLY
    start_date DATE NOT NULL,
    number_of_installments INT NOT NULL,
    payment_amount_per_installment DECIMAL(10,2) NOT NULL,
    
    -- Refinanciamiento (RN-03)
    previous_loan_id UUID,
    status VARCHAR(20) DEFAULT 'ACTIVE', -- ACTIVE, PAID, REFINANCED, DEFAULTED
    
    created_at TIMESTAMP DEFAULT NOW(),
    
    CONSTRAINT fk_loans_client FOREIGN KEY (client_id) REFERENCES clients(id),
    CONSTRAINT fk_loans_previous_loan FOREIGN KEY (previous_loan_id) REFERENCES loans(id)
);

COMMENT ON COLUMN loans.principal_amount IS 'Dinero real entregado al cliente';
COMMENT ON COLUMN loans.total_payable_amount IS 'Dinero total a recuperar (Capital + Interés)';
COMMENT ON COLUMN loans.frequency IS 'DAILY (Lunes-Sabado), WEEKLY';
COMMENT ON COLUMN loans.previous_loan_id IS 'Self-reference para rastrear deuda anterior en refinanciamientos';

-- ==========================================
-- TABLA: AMORTIZATION_SCHEDULE (Calendario)
-- ==========================================
CREATE TABLE amortization_schedule (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    loan_id UUID NOT NULL,
    
    installment_number INT NOT NULL,
    due_date DATE NOT NULL,
    
    expected_amount DECIMAL(10,2) NOT NULL,
    paid_amount DECIMAL(10,2) DEFAULT 0.00,
    
    -- Semáforo Visual (RN-02)
    status VARCHAR(20) DEFAULT 'PENDING', -- PENDING, PAID, PARTIAL, LATE
    
    last_payment_date TIMESTAMP,
    
    CONSTRAINT fk_amortization_loan FOREIGN KEY (loan_id) REFERENCES loans(id) ON DELETE CASCADE,
    CONSTRAINT uq_loan_installment UNIQUE (loan_id, installment_number)
);

COMMENT ON COLUMN amortization_schedule.due_date IS 'Fecha de pago (Excluye domingos automáticamente)';
COMMENT ON COLUMN amortization_schedule.status IS 'Semáforo: PENDING (Blanco), PAID (Verde), PARTIAL (Amarillo), LATE (Rojo)';

-- ==========================================
-- TABLA: PAYMENTS (Transacciones Reales)
-- ==========================================
CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    loan_id UUID,
    collector_id UUID,
    
    amount DECIMAL(10,2) NOT NULL,
    payment_date TIMESTAMP DEFAULT NOW(),
    
    -- Auditoría GPS (RF-06)
    gps_lat DECIMAL(10,8),
    gps_lng DECIMAL(10,8),
    
    -- Sincronización Offline (CE-03)
    app_transaction_id UUID NOT NULL,
    is_synced BOOLEAN DEFAULT TRUE,
    
    -- Pasarela Híbrida (RF-09)
    payment_method VARCHAR(20) DEFAULT 'CASH', -- CASH, MERCADO_PAGO, STRIPE, OXXO
    external_reference_id VARCHAR(100),
    
    -- Metadatos Flexibles (JSONB de Postgres)
    metadata JSONB,
    notes TEXT,
    
    CONSTRAINT fk_payments_loan FOREIGN KEY (loan_id) REFERENCES loans(id),
    CONSTRAINT fk_payments_collector FOREIGN KEY (collector_id) REFERENCES users(id)
);

COMMENT ON COLUMN payments.collector_id IS 'Si es CASH, lleva ID de cobrador. Si es digital, es NULL';
COMMENT ON COLUMN payments.gps_lat IS 'Latitud de dónde ocurrió el pago realmente (Auditoría)';
COMMENT ON COLUMN payments.app_transaction_id IS 'Idempotency Key generada en el celular para evitar duplicados offline';
COMMENT ON COLUMN payments.metadata IS 'JSON flexible. Ej: { "bank": "BBVA", "card_last4": "4242" }';