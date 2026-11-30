-- Datos de ejemplo SOLO para desarrollo (perfil 'dev'). Nunca en produccion.
-- Repetible e idempotente: usa ON CONFLICT / WHERE NOT EXISTS.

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
