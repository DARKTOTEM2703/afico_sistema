-- Un alta reenviada (doble clic, red lenta, respuesta perdida) no crea otro préstamo.
-- Aditiva: no toca datos existentes. Sin llave foránea a propósito: es solo la memoria de los envíos.
CREATE TABLE loan_requests (
    request_id  UUID PRIMARY KEY,
    fingerprint VARCHAR(300) NOT NULL,
    loan_id     BIGINT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
