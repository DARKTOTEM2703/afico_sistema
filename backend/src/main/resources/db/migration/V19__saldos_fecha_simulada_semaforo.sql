-- V19: cálculo por cuota fija sobre saldos, fecha simulada y rangos del semáforo.
-- Solo AGREGA. Los préstamos existentes quedan como FLAT: conservan importes y calendario, no se recalculan.
-- Reversa: backend/db/rollback/V19__reversa.sql
ALTER TABLE loans ADD COLUMN interest_method VARCHAR(12) NOT NULL DEFAULT 'FLAT'
    CONSTRAINT loans_interest_method_check CHECK (interest_method IN ('FLAT', 'AMORTIZED'));
ALTER TABLE loans ADD COLUMN term_months SMALLINT CHECK (term_months > 0);
-- Fecha de negocio en que se otorgó; NULL en los anteriores (se usa la fecha de creación)
ALTER TABLE loans ADD COLUMN granted_on DATE;

ALTER TABLE loans DROP CONSTRAINT IF EXISTS loans_payment_status_check;
ALTER TABLE loans ADD CONSTRAINT loans_payment_status_check
    CHECK (payment_status IN ('AL_CORRIENTE', 'ATRASADO', 'MUY_ATRASADO', 'PROLONGADO'));

-- Días que la fecha de negocio va por delante de la real. La última fila es la vigente.
CREATE TABLE simulation_date_changes (
    id          BIGSERIAL PRIMARY KEY,
    offset_days INTEGER   NOT NULL CHECK (offset_days >= 0),
    changed_by  UUID      NOT NULL,
    changed_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE delinquency_ranges (
    id                 BIGSERIAL PRIMARY KEY,
    recent_max_days    INTEGER   NOT NULL CHECK (recent_max_days >= 1),
    follow_up_max_days INTEGER   NOT NULL,
    changed_by         UUID      NOT NULL,
    changed_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT delinquency_ranges_order CHECK (follow_up_max_days > recent_max_days)
);
