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
    user_id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    phone_number VARCHAR(20),
    role VARCHAR(20) NOT NULL, -- Enum: ADMIN, COBRADOR, CLIENTE, SECRETARIA
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE', -- Enum: ACTIVE, INACTIVE, SUSPENDED
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    last_login TIMESTAMP,
    magic_link_token VARCHAR(36) UNIQUE,
    magic_link_expires_at TIMESTAMP,
    requires_password_change BOOLEAN DEFAULT FALSE,
    zone VARCHAR(255)
);

-- Índices para optimizar queries comunes
CREATE INDEX idx_email ON users(email);
CREATE INDEX idx_status_role ON users(status, role);
CREATE INDEX idx_magic_link_token ON users(magic_link_token);
CREATE INDEX idx_zone ON users(zone);

COMMENT ON COLUMN users.role IS 'Valores permitidos: ADMIN, COBRADOR, CLIENTE, SECRETARIA';
COMMENT ON COLUMN users.status IS 'Valores permitidos: ACTIVE, INACTIVE, SUSPENDED';

-- NOTE: Tables clients, loans, payments are now created in V7__create_clients_loans_and_payments.sql
-- This migration only creates the users table which is needed for authentication.