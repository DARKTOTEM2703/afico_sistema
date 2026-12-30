-- V16: los tokens de renovación y de enlaces de acceso se guardan como SHA-256 (hex), no en claro.
-- Convierte los existentes, así que las sesiones abiertas y los enlaces ya enviados siguen funcionando.
-- No es reversible: volver a una versión anterior de la aplicación obliga a iniciar sesión y reemitir enlaces.
-- Aplicar sin instancias de la versión anterior atendiendo (guardarían tokens en claro).

ALTER TABLE refresh_tokens ALTER COLUMN token TYPE VARCHAR(64);
UPDATE refresh_tokens SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');
COMMENT ON COLUMN refresh_tokens.token IS 'SHA-256 del token de renovación';

ALTER TABLE users ALTER COLUMN magic_link_token TYPE VARCHAR(64);
UPDATE users SET magic_link_token = encode(sha256(convert_to(magic_link_token, 'UTF8')), 'hex')
 WHERE magic_link_token IS NOT NULL;

ALTER TABLE clients ALTER COLUMN magic_link_token TYPE VARCHAR(64) USING magic_link_token::text;
UPDATE clients SET magic_link_token = encode(sha256(convert_to(magic_link_token, 'UTF8')), 'hex')
 WHERE magic_link_token IS NOT NULL;
