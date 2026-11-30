-- Migración V4: Refresh Tokens y Rate Limiting
-- Fecha: 2026-02-01
-- Descripción: Agrega tablas para refresh tokens y control de intentos de login

-- ========== Tabla: refresh_tokens ==========
CREATE TABLE refresh_tokens (
    id BIGSERIAL PRIMARY KEY,
    token VARCHAR(36) NOT NULL UNIQUE,
    user_id UUID NOT NULL, -- Reference to users(user_id)
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMP,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    device_info VARCHAR(500),
    ip_address VARCHAR(45),
    user_agent VARCHAR(500),
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- Índices para refresh_tokens
CREATE INDEX idx_refresh_token ON refresh_tokens(token);
CREATE INDEX idx_refresh_token_user_id ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_token_expires_at ON refresh_tokens(expires_at);
CREATE INDEX idx_refresh_token_revoked ON refresh_tokens(revoked);

-- Comentarios
COMMENT ON TABLE refresh_tokens IS 'Tokens de refresco para extender sesiones de usuario (7 días)';
COMMENT ON COLUMN refresh_tokens.token IS 'Token UUID único para renovar JWT';
COMMENT ON COLUMN refresh_tokens.expires_at IS 'Fecha de expiración del refresh token (7 días por defecto)';
COMMENT ON COLUMN refresh_tokens.revoked IS 'Si está revocado, no se puede usar (logout manual)';
COMMENT ON COLUMN refresh_tokens.device_info IS 'Información del dispositivo (Mobile, Desktop, etc.)';
COMMENT ON COLUMN refresh_tokens.ip_address IS 'IP desde donde se creó el token';
COMMENT ON COLUMN refresh_tokens.user_agent IS 'User-Agent del navegador/app';

-- ========== Tabla: login_attempts ==========
CREATE TABLE login_attempts (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    ip_address VARCHAR(45),
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    last_failed_at TIMESTAMP,
    locked_until TIMESTAMP,
    is_locked BOOLEAN NOT NULL DEFAULT FALSE
);

-- Índices para login_attempts
CREATE INDEX idx_login_attempts_email ON login_attempts(email);
CREATE INDEX idx_login_attempts_ip_address ON login_attempts(ip_address);
CREATE INDEX idx_login_attempts_locked_until ON login_attempts(locked_until);
CREATE INDEX idx_login_attempts_email_ip ON login_attempts(email, ip_address);

-- Comentarios
COMMENT ON TABLE login_attempts IS 'Control de intentos de login fallidos para rate limiting';
COMMENT ON COLUMN login_attempts.email IS 'Email del usuario que intentó hacer login';
COMMENT ON COLUMN login_attempts.failed_attempts IS 'Número de intentos fallidos consecutivos';
COMMENT ON COLUMN login_attempts.locked_until IS 'Fecha hasta la cual está bloqueado (NULL si no está bloqueado)';
COMMENT ON COLUMN login_attempts.is_locked IS 'Indica si la cuenta está actualmente bloqueada';
