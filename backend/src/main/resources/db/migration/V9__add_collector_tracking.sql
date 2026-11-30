-- V10__add_collector_tracking.sql
-- Agregar tracking de ubicación de cobradores y campo collector_id en loans

-- Tabla para tracking de ubicación de cobradores
CREATE TABLE IF NOT EXISTS collector_locations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    collector_id UUID NOT NULL,
    latitude DECIMAL(10, 8) NOT NULL,
    longitude DECIMAL(11, 8) NOT NULL,
    accuracy DECIMAL(10, 2),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_collector_locations_user
        FOREIGN KEY (collector_id) REFERENCES users(user_id)
);

-- Índice para búsquedas rápidas por cobrador y fecha
CREATE INDEX IF NOT EXISTS idx_collector_locations_collector_timestamp 
    ON collector_locations(collector_id, timestamp DESC);

-- Agregar campo collector_id a loans si no existe
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'loans' AND column_name = 'collector_id'
    ) THEN
        ALTER TABLE loans ADD COLUMN collector_id UUID;
        
        -- FK a users (opcional, puede ser null)
        ALTER TABLE loans ADD CONSTRAINT fk_loans_collector
            FOREIGN KEY (collector_id) REFERENCES users(user_id);
    END IF;
END $$;

-- Índice para buscar préstamos por cobrador
CREATE INDEX IF NOT EXISTS idx_loans_collector_id 
    ON loans(collector_id) WHERE collector_id IS NOT NULL;

-- Tabla de visitas (para registrar visitas sin pago)
CREATE TABLE IF NOT EXISTS collector_visits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    collector_id UUID NOT NULL,
    client_id BIGINT NOT NULL,
    loan_id BIGINT,
    latitude DECIMAL(10, 8),
    longitude DECIMAL(11, 8),
    notes TEXT,
    payment_collected BOOLEAN DEFAULT FALSE,
    visit_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_collector_visits_user
        FOREIGN KEY (collector_id) REFERENCES users(user_id),
    CONSTRAINT fk_collector_visits_client
        FOREIGN KEY (client_id) REFERENCES clients(id)
);

-- Índice para visitas por cobrador
CREATE INDEX IF NOT EXISTS idx_collector_visits_collector_date 
    ON collector_visits(collector_id, visit_date DESC);

-- Índice para visitas por cliente
CREATE INDEX IF NOT EXISTS idx_collector_visits_client 
    ON collector_visits(client_id);
