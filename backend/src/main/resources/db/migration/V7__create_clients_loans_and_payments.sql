-- =====================================================
-- V7: Create Clients, Loans and Payments Tables
-- =====================================================
-- Purpose: Complete the payment system with clients, loans and payment records
-- Author: Afico Development Team
-- Date: 2026-01-23
-- =====================================================

-- Drop existing tables if they exist (from V1)
DROP TABLE IF EXISTS payments CASCADE;
DROP TABLE IF EXISTS loans CASCADE;
DROP TABLE IF EXISTS clients CASCADE;

-- =====================================================
-- 1. CLIENTS TABLE
-- =====================================================
CREATE TABLE clients (
    id BIGSERIAL PRIMARY KEY,
    client_code VARCHAR(20) UNIQUE NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(20) NOT NULL,
    address TEXT NOT NULL,
    city VARCHAR(100) DEFAULT 'Mérida',
    state VARCHAR(100) DEFAULT 'Yucatán',
    postal_code VARCHAR(10),
    latitude DECIMAL(10, 7),
    longitude DECIMAL(10, 7),
    identification_number VARCHAR(50),
    date_of_birth DATE,
    status VARCHAR(20) DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED')),
    credit_score INTEGER DEFAULT 0,
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID -- Reference to users(id) but without FK constraint
);

-- Indexes for clients
CREATE INDEX idx_clients_client_code ON clients(client_code);
CREATE INDEX idx_clients_email ON clients(email);
CREATE INDEX idx_clients_phone ON clients(phone);
CREATE INDEX idx_clients_status ON clients(status);
CREATE INDEX idx_clients_location ON clients(latitude, longitude);

COMMENT ON TABLE clients IS 'Client information with contact and location details';
COMMENT ON COLUMN clients.client_code IS 'Unique client identifier code (e.g., CLI001)';
COMMENT ON COLUMN clients.latitude IS 'GPS latitude for client location';
COMMENT ON COLUMN clients.longitude IS 'GPS longitude for client location';
COMMENT ON COLUMN clients.credit_score IS 'Internal credit score (0-100)';

-- =====================================================
-- 2. LOANS TABLE
-- =====================================================
CREATE TABLE loans (
    id BIGSERIAL PRIMARY KEY,
    loan_code VARCHAR(20) UNIQUE NOT NULL,
    client_id BIGINT NOT NULL REFERENCES clients(id) ON DELETE CASCADE,
    collector_id UUID, -- Reference to users(id) but without FK
    amount DECIMAL(15, 2) NOT NULL CHECK (amount > 0),
    interest_rate DECIMAL(5, 2) NOT NULL DEFAULT 0.00 CHECK (interest_rate >= 0),
    total_amount DECIMAL(15, 2) NOT NULL CHECK (total_amount > 0),
    paid_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00 CHECK (paid_amount >= 0),
    balance DECIMAL(15, 2) NOT NULL CHECK (balance >= 0),
    payment_frequency VARCHAR(20) DEFAULT 'DAILY' CHECK (payment_frequency IN ('DAILY', 'WEEKLY', 'BIWEEKLY', 'MONTHLY')),
    payment_amount DECIMAL(15, 2) NOT NULL CHECK (payment_amount > 0),
    start_date DATE NOT NULL,
    due_date DATE NOT NULL,
    last_payment_date DATE,
    next_payment_date DATE,
    days_overdue INTEGER DEFAULT 0,
    status VARCHAR(20) DEFAULT 'ACTIVE' CHECK (status IN ('PENDING', 'ACTIVE', 'PAID', 'OVERDUE', 'DEFAULTED', 'CANCELLED')),
    payment_status VARCHAR(20) DEFAULT 'AL_CORRIENTE' CHECK (payment_status IN ('AL_CORRIENTE', 'ATRASADO', 'MUY_ATRASADO')),
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID -- Reference to users(id) but without FK constraint
);

-- Indexes for loans
CREATE INDEX idx_loans_loan_code ON loans(loan_code);
CREATE INDEX idx_loans_client_id ON loans(client_id);
CREATE INDEX idx_loans_collector_id ON loans(collector_id);
CREATE INDEX idx_loans_status ON loans(status);
CREATE INDEX idx_loans_payment_status ON loans(payment_status);
CREATE INDEX idx_loans_next_payment_date ON loans(next_payment_date);
CREATE INDEX idx_loans_days_overdue ON loans(days_overdue);

COMMENT ON TABLE loans IS 'Loan information with payment tracking';
COMMENT ON COLUMN loans.loan_code IS 'Unique loan identifier code (e.g., LOAN001)';
COMMENT ON COLUMN loans.payment_frequency IS 'How often payments are due';
COMMENT ON COLUMN loans.days_overdue IS 'Number of days payment is overdue';
COMMENT ON COLUMN loans.payment_status IS 'Current payment status for collectors';

-- =====================================================
-- 3. PAYMENTS TABLE
-- =====================================================
CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    payment_code VARCHAR(20) UNIQUE NOT NULL,
    loan_id BIGINT NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    client_id BIGINT NOT NULL REFERENCES clients(id) ON DELETE CASCADE,
    collector_id UUID NOT NULL, -- Reference to users(id) but without FK
    amount DECIMAL(15, 2) NOT NULL CHECK (amount > 0),
    payment_method VARCHAR(20) DEFAULT 'EFECTIVO' CHECK (payment_method IN ('EFECTIVO', 'TRANSFERENCIA', 'TARJETA', 'CHEQUE')),
    payment_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    -- QR Validation
    qr_code_used VARCHAR(100),
    qr_validated BOOLEAN DEFAULT false,
    qr_validation_time TIMESTAMP,
    
    -- GPS Validation
    collector_latitude DECIMAL(10, 7),
    collector_longitude DECIMAL(10, 7),
    client_latitude DECIMAL(10, 7),
    client_longitude DECIMAL(10, 7),
    distance_meters DECIMAL(10, 2),
    gps_validated BOOLEAN DEFAULT false,
    gps_validation_time TIMESTAMP,
    
    -- Receipt and Notes
    receipt_image_url TEXT,
    notes TEXT,
    confirmation_sent BOOLEAN DEFAULT false,
    confirmation_sent_at TIMESTAMP,
    
    -- Metadata
    status VARCHAR(20) DEFAULT 'COMPLETED' CHECK (status IN ('PENDING', 'COMPLETED', 'CANCELLED', 'REFUNDED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for payments
CREATE INDEX idx_payments_payment_code ON payments(payment_code);
CREATE INDEX idx_payments_loan_id ON payments(loan_id);
CREATE INDEX idx_payments_client_id ON payments(client_id);
CREATE INDEX idx_payments_collector_id ON payments(collector_id);
CREATE INDEX idx_payments_payment_date ON payments(payment_date);
CREATE INDEX idx_payments_status ON payments(status);
CREATE INDEX idx_payments_qr_validated ON payments(qr_validated);
CREATE INDEX idx_payments_gps_validated ON payments(gps_validated);

COMMENT ON TABLE payments IS 'Payment records with QR and GPS validation';
COMMENT ON COLUMN payments.qr_code_used IS 'The QR code scanned by collector';
COMMENT ON COLUMN payments.qr_validated IS 'Whether QR validation passed';
COMMENT ON COLUMN payments.distance_meters IS 'Distance between collector and client in meters';
COMMENT ON COLUMN payments.gps_validated IS 'Whether GPS validation passed (<100m)';
COMMENT ON COLUMN payments.receipt_image_url IS 'MinIO URL of receipt photo';

-- =====================================================
-- 4. PAYMENT SCHEDULE TABLE (Optional - for tracking expected payments)
-- =====================================================
CREATE TABLE payment_schedules (
    id BIGSERIAL PRIMARY KEY,
    loan_id BIGINT NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    payment_number INTEGER NOT NULL,
    due_date DATE NOT NULL,
    expected_amount DECIMAL(15, 2) NOT NULL CHECK (expected_amount > 0),
    paid_amount DECIMAL(15, 2) DEFAULT 0.00,
    status VARCHAR(20) DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PAID', 'PARTIAL', 'OVERDUE')),
    payment_id BIGINT REFERENCES payments(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(loan_id, payment_number)
);

CREATE INDEX idx_payment_schedules_loan_id ON payment_schedules(loan_id);
CREATE INDEX idx_payment_schedules_due_date ON payment_schedules(due_date);
CREATE INDEX idx_payment_schedules_status ON payment_schedules(status);

COMMENT ON TABLE payment_schedules IS 'Expected payment schedule for each loan';

-- =====================================================
-- 5. COLLECTOR ZONES TABLE
-- =====================================================
CREATE TABLE collector_zones (
    id BIGSERIAL PRIMARY KEY,
    collector_id UUID NOT NULL, -- Reference to users(id) but without FK
    zone_name VARCHAR(100) NOT NULL,
    description TEXT,
    coverage_radius_km DECIMAL(10, 2) DEFAULT 5.00,
    center_latitude DECIMAL(10, 7),
    center_longitude DECIMAL(10, 7),
    color VARCHAR(7) DEFAULT '#3B82F6',
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_collector_zones_collector_id ON collector_zones(collector_id);
CREATE INDEX idx_collector_zones_active ON collector_zones(active);

COMMENT ON TABLE collector_zones IS 'Zones assigned to collectors for route planning';

-- =====================================================
-- 6. TRIGGERS FOR updated_at
-- =====================================================
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER update_clients_updated_at BEFORE UPDATE ON clients
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_loans_updated_at BEFORE UPDATE ON loans
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_payments_updated_at BEFORE UPDATE ON payments
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_payment_schedules_updated_at BEFORE UPDATE ON payment_schedules
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_collector_zones_updated_at BEFORE UPDATE ON collector_zones
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- =====================================================
-- 7. SAMPLE DATA / SEEDERS
-- =====================================================

-- Insert sample clients (matching the coordinates in CollectorRouteController)
INSERT INTO clients (client_code, full_name, email, phone, address, latitude, longitude, status, created_at) VALUES
('CLI001', 'María López', 'maria.lopez@example.com', '999-000-0000', 'Calle 54 x 37, Centro, Mérida, Yucatán', 20.9674, -89.6237, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI002', 'Carlos Hernández', 'carlos.hernandez@example.com', '999-000-0000', 'Av. Itzáes 234, Col. García Ginerés', 20.9742, -89.6195, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI003', 'Ana Martínez', 'ana.martinez@example.com', '999-000-0000', 'Calle 60 x 51, Centro Histórico', 20.9679, -89.6248, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI004', 'Luis Ramírez', 'luis.ramirez@example.com', '999-000-0000', 'Calle 25 #123, Col. México Norte', 20.9823, -89.6142, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI005', 'Patricia Sánchez', 'patricia.sanchez@example.com', '999-000-0000', 'Calle 45 #567, Fracc. Las Américas', 20.9565, -89.6328, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI006', 'Roberto Torres', 'roberto.torres@example.com', '999-000-0000', 'Av. Prolongación Montejo 123', 21.0015, -89.6234, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI007', 'Elena Flores', 'elena.flores@example.com', '999-000-0000', 'Calle 42 #234, Col. San Antonio Cinta', 20.9543, -89.6512, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI008', 'Miguel Ángel Castro', 'miguel.castro@example.com', '999-000-0000', 'Av. Itzáes x 59, Col. Centro', 20.9698, -89.6201, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI009', 'Carmen Ruiz', 'carmen.ruiz@example.com', '999-000-0000', 'Calle 65 #456, Col. Centro', 20.9712, -89.6223, 'ACTIVE', CURRENT_TIMESTAMP),
('CLI010', 'José Luis Vargas', 'jose.vargas@example.com', '999-000-0000', 'Circuito Colonias 789, Col. Montes de Amé', 20.9892, -89.6089, 'ACTIVE', CURRENT_TIMESTAMP)
ON CONFLICT (client_code) DO NOTHING;

-- Get the first user (admin) to assign as creator
DO $$
DECLARE
    admin_user_id UUID;
    collector_user_id UUID;
BEGIN
    -- Get admin user
    SELECT user_id INTO admin_user_id FROM users WHERE role = 'ADMIN' LIMIT 1;
    
    -- Get first collector
    SELECT user_id INTO collector_user_id FROM users WHERE role = 'COBRADOR' LIMIT 1;
    
    -- Insert sample loans
    INSERT INTO loans (loan_code, client_id, collector_id, amount, interest_rate, total_amount, paid_amount, balance, payment_frequency, payment_amount, start_date, due_date, next_payment_date, days_overdue, status, payment_status, created_by, created_at)
    SELECT 
        'LOAN001',
        (SELECT id FROM clients WHERE client_code = 'CLI001'),
        collector_user_id,
        5000.00,
        10.00,
        5500.00,
        4850.00,
        650.00,
        'DAILY',
        150.00,
        CURRENT_DATE - INTERVAL '30 days',
        CURRENT_DATE + INTERVAL '5 days',
        CURRENT_DATE,
        3,
        'ACTIVE',
        'ATRASADO',
        admin_user_id,
        CURRENT_TIMESTAMP
    WHERE NOT EXISTS (SELECT 1 FROM loans WHERE loan_code = 'LOAN001');
    
    INSERT INTO loans (loan_code, client_id, collector_id, amount, interest_rate, total_amount, paid_amount, balance, payment_frequency, payment_amount, start_date, due_date, next_payment_date, days_overdue, status, payment_status, created_by, created_at)
    SELECT 
        'LOAN002',
        (SELECT id FROM clients WHERE client_code = 'CLI002'),
        collector_user_id,
        8000.00,
        10.00,
        8800.00,
        8600.00,
        200.00,
        'DAILY',
        200.00,
        CURRENT_DATE - INTERVAL '40 days',
        CURRENT_DATE + INTERVAL '1 days',
        CURRENT_DATE,
        0,
        'ACTIVE',
        'AL_CORRIENTE',
        admin_user_id,
        CURRENT_TIMESTAMP
    WHERE NOT EXISTS (SELECT 1 FROM loans WHERE loan_code = 'LOAN002');
    
    INSERT INTO loans (loan_code, client_id, collector_id, amount, interest_rate, total_amount, paid_amount, balance, payment_frequency, payment_amount, start_date, due_date, next_payment_date, days_overdue, status, payment_status, created_by, created_at)
    SELECT 
        'LOAN003',
        (SELECT id FROM clients WHERE client_code = 'CLI003'),
        collector_user_id,
        6000.00,
        10.00,
        6600.00,
        4800.00,
        1800.00,
        'DAILY',
        180.00,
        CURRENT_DATE - INTERVAL '35 days',
        CURRENT_DATE + INTERVAL '10 days',
        CURRENT_DATE,
        10,
        'ACTIVE',
        'MUY_ATRASADO',
        admin_user_id,
        CURRENT_TIMESTAMP
    WHERE NOT EXISTS (SELECT 1 FROM loans WHERE loan_code = 'LOAN003');
    
    INSERT INTO loans (loan_code, client_id, collector_id, amount, interest_rate, total_amount, paid_amount, balance, payment_frequency, payment_amount, start_date, due_date, next_payment_date, days_overdue, status, payment_status, created_by, created_at)
    SELECT 
        'LOAN004',
        (SELECT id FROM clients WHERE client_code = 'CLI004'),
        collector_user_id,
        10000.00,
        10.00,
        11000.00,
        10780.00,
        220.00,
        'DAILY',
        220.00,
        CURRENT_DATE - INTERVAL '45 days',
        CURRENT_DATE + INTERVAL '1 days',
        CURRENT_DATE,
        0,
        'ACTIVE',
        'AL_CORRIENTE',
        admin_user_id,
        CURRENT_TIMESTAMP
    WHERE NOT EXISTS (SELECT 1 FROM loans WHERE loan_code = 'LOAN004');
    
    INSERT INTO loans (loan_code, client_id, collector_id, amount, interest_rate, total_amount, paid_amount, balance, payment_frequency, payment_amount, start_date, due_date, next_payment_date, days_overdue, status, payment_status, created_by, created_at)
    SELECT 
        'LOAN005',
        (SELECT id FROM clients WHERE client_code = 'CLI005'),
        collector_user_id,
        7500.00,
        10.00,
        8250.00,
        7000.00,
        1250.00,
        'DAILY',
        250.00,
        CURRENT_DATE - INTERVAL '32 days',
        CURRENT_DATE + INTERVAL '5 days',
        CURRENT_DATE,
        5,
        'ACTIVE',
        'ATRASADO',
        admin_user_id,
        CURRENT_TIMESTAMP
    WHERE NOT EXISTS (SELECT 1 FROM loans WHERE loan_code = 'LOAN005');
    
END $$;

-- =====================================================
-- 8. GRANT PERMISSIONS
-- =====================================================
-- Grant necessary permissions (adjust based on your PostgreSQL user)
-- GRANT ALL PRIVILEGES ON TABLE clients TO afico_user;
-- GRANT ALL PRIVILEGES ON TABLE loans TO afico_user;
-- GRANT ALL PRIVILEGES ON TABLE payments TO afico_user;
-- GRANT ALL PRIVILEGES ON TABLE payment_schedules TO afico_user;
-- GRANT ALL PRIVILEGES ON TABLE collector_zones TO afico_user;

-- Grant sequence permissions
-- GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO afico_user;
