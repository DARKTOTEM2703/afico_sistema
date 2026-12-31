-- V20: liquidación sin interés no generado, y condiciones de mora con fecha efectiva, autorización y auditoría.
-- Solo AGREGA columnas y tablas. No modifica ni borra filas: los préstamos existentes calculan igual que antes.
-- Reversa: backend/db/rollback/V20__reversa.sql

-- 1. Interés pactado que NO se cobró por liquidar antes. Lo pactado (interest_amount, total_amount) no se reescribe.
ALTER TABLE payment_schedules ADD COLUMN interest_not_charged DECIMAL(15, 2) NOT NULL DEFAULT 0
    CHECK (interest_not_charged >= 0);
ALTER TABLE loans ADD COLUMN interest_not_charged DECIMAL(15, 2) NOT NULL DEFAULT 0
    CHECK (interest_not_charged >= 0);

-- 2. Cómo se calculó cada liquidación o refinanciamiento. Se anula (no se borra) si el pago se devuelve.
CREATE TABLE loan_settlements (
    id                   BIGSERIAL PRIMARY KEY,
    loan_id              BIGINT         NOT NULL REFERENCES loans(id),
    kind                 VARCHAR(10)    NOT NULL CHECK (kind IN ('PAYOFF', 'REFINANCE')),
    settled_on           DATE           NOT NULL,
    payment_id           BIGINT         REFERENCES payments(id),
    new_loan_id          BIGINT         REFERENCES loans(id),
    principal            DECIMAL(15, 2) NOT NULL,
    interest_overdue     DECIMAL(15, 2) NOT NULL,
    interest_current     DECIMAL(15, 2) NOT NULL,
    moratory             DECIMAL(15, 2) NOT NULL,
    credit_used          DECIMAL(15, 2) NOT NULL,
    amount               DECIMAL(15, 2) NOT NULL CHECK (amount >= 0),
    interest_not_charged DECIMAL(15, 2) NOT NULL CHECK (interest_not_charged >= 0),
    created_by           UUID,
    created_at           TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    voided_by            UUID,
    voided_at            TIMESTAMP,
    simulated            BOOLEAN        NOT NULL DEFAULT TRUE CONSTRAINT settlements_only_simulated CHECK (simulated)
);
CREATE INDEX idx_loan_settlements_loan ON loan_settlements(loan_id, id);

-- 3. Desde qué día rige cada fila de condiciones. NULL (filas anteriores): desde siempre, como hasta ahora.
ALTER TABLE loan_moratory_terms ADD COLUMN effective_from DATE;

-- 4. Auditoría de cada cambio de condiciones de mora. Reducir lo que se debe o corregir hacia atrás exige motivo y
--    la autorización de otra persona.
CREATE TABLE moratory_terms_changes (
    id                 BIGSERIAL PRIMARY KEY,
    loan_id            BIGINT         NOT NULL REFERENCES loans(id),
    rate               DECIMAL(9, 6)  CHECK (rate >= 0),
    rate_period        VARCHAR(10)    CHECK (rate_period IN ('ANNUAL', 'MONTHLY', 'DAILY')),
    day_basis          SMALLINT       CHECK (day_basis IN (30, 360, 365)),
    rounding           VARCHAR(10)    CHECK (rounding IN ('HALF_UP', 'HALF_EVEN', 'DOWN')),
    accrual_start      DATE,
    contract_reference VARCHAR(200),
    effective_from     DATE           NOT NULL,
    retroactive        BOOLEAN        NOT NULL,
    reduces            BOOLEAN        NOT NULL,
    reason             VARCHAR(500),
    moratory_before    DECIMAL(15, 2) NOT NULL, -- mora por cobrar el día de la solicitud
    moratory_after     DECIMAL(15, 2) NOT NULL, -- la que quedaría con el cambio
    status             VARCHAR(10)    NOT NULL CHECK (status IN ('REQUESTED', 'APPLIED', 'REJECTED')),
    requested_by       UUID           NOT NULL,
    requested_at       TIMESTAMP      NOT NULL,
    decided_by         UUID,
    decided_at         TIMESTAMP,
    closing_note       VARCHAR(500),
    terms_id           BIGINT         REFERENCES loan_moratory_terms(id),
    CONSTRAINT terms_change_protected CHECK (status <> 'APPLIED' OR NOT (retroactive OR reduces)
        OR (decided_by IS NOT NULL AND decided_by <> requested_by AND reason IS NOT NULL))
);
CREATE INDEX idx_terms_changes_loan ON moratory_terms_changes(loan_id, id);
CREATE UNIQUE INDEX uk_terms_changes_pending ON moratory_terms_changes(loan_id) WHERE status = 'REQUESTED';

-- La auditoría no se borra, y una solicitud resuelta ya no cambia
CREATE FUNCTION protect_terms_change_history() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' OR OLD.status <> 'REQUESTED' THEN
        RAISE EXCEPTION 'La auditoría de condiciones de mora no se modifica ni se borra';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER moratory_terms_changes_protected BEFORE UPDATE OR DELETE ON moratory_terms_changes
    FOR EACH ROW EXECUTE FUNCTION protect_terms_change_history();
