-- V2__add_applications_and_roles.sql
-- Añade la tabla loan_applications y actualiza role check en users

-- 1. Asegúrate de que la extensión uuid-ossp o gen_random_uuid esté disponible según tu imagen de Postgres
-- Si usas postgres:alpine o oficial, puedes crear la extensión en un init script o manualmente.

-- 2. Actualizar constraint de roles (si existe la tabla users con columna role)
ALTER TABLE IF EXISTS users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE IF EXISTS users ADD CONSTRAINT users_role_check 
  CHECK (role IN ('ADMIN', 'COBRADOR', 'CLIENTE', 'SECRETARIA'));

-- 3. Tabla de solicitudes de préstamos (Loan Applications)
CREATE TABLE IF NOT EXISTS loan_applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id UUID,

    -- Datos personales
    full_name VARCHAR(150),
    first_name VARCHAR(80),
    last_name VARCHAR(80),
    phone VARCHAR(30),
    rfc VARCHAR(13),

    -- Ubicación del local (para cobradores / repartidores)
    address TEXT NOT NULL,
    geo_lat NUMERIC(10,8) NOT NULL,
    geo_lng NUMERIC(11,8) NOT NULL,

    -- URLs de documentos (STORAGE externo: S3, MinIO, DigitalOcean Spaces)
    ine_front_url TEXT,
    ine_back_url TEXT,
    shop_photo_url TEXT,
    proof_of_address_url TEXT,

    -- Configuración del préstamo solicitado
    requested_amount NUMERIC(14,2),
    payment_plan VARCHAR(50) DEFAULT '26_DAYS', -- 26_DAYS, 52_DAYS, 80_DAYS, OTHER
    custom_plan_description TEXT,

    -- Estado del flujo de revisión
    status VARCHAR(30) DEFAULT 'PENDING_REVIEW', -- PENDING_REVIEW, APPROVED, REJECTED, NEEDS_INFO
    reviewed_by UUID,
    reviewed_at TIMESTAMP,
    rejection_reason TEXT,

    created_at TIMESTAMP DEFAULT now(),
    updated_at TIMESTAMP DEFAULT now()
);

-- 4. Índices para búsquedas rápidas
CREATE INDEX IF NOT EXISTS idx_loan_applications_client_id ON loan_applications(client_id);
CREATE INDEX IF NOT EXISTS idx_loan_applications_status ON loan_applications(status);
CREATE INDEX IF NOT EXISTS idx_loan_applications_geo ON loan_applications USING gist ( ST_MakePoint(CAST(geo_lng AS double precision), CAST(geo_lat AS double precision)) );

-- Nota: La expresión de índice geo usa PostGIS si está disponible; si no tienes PostGIS, elimina o ajusta ese índice.

-- 5. Crear tabla opcional para logs de auditoría de GPS (si quieres registrar cambios)
CREATE TABLE IF NOT EXISTS application_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL,
    actor_id UUID,
    action VARCHAR(80) NOT NULL,
    detail TEXT,
    created_at TIMESTAMP DEFAULT now()
);

-- Fin de migración V2
