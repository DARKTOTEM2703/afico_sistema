-- V17: política de pagos, mora, saldo a favor y devoluciones.
-- Solo AGREGA: columnas con valor por defecto y tablas nuevas. No modifica ni borra filas existentes.
-- Reversa documentada en backend/db/rollback/V17__reversa.sql

-- 1. Saldo a favor: dinero recibido que todavía no se aplica a ninguna cuota.
ALTER TABLE loans ADD COLUMN advance_amount DECIMAL(15, 2) NOT NULL DEFAULT 0 CHECK (advance_amount >= 0);
-- Evidencia opcional de la autorización firmada del cliente sobre su pago adelantado.
ALTER TABLE loans ADD COLUMN advance_consent_reference VARCHAR(200);
ALTER TABLE loans ADD COLUMN advance_consent_recorded_by UUID;
ALTER TABLE loans ADD COLUMN advance_consent_recorded_at TIMESTAMP;
COMMENT ON COLUMN loans.advance_amount IS 'Saldo a favor. No reduce capital: se aplica a cada cuota el día que vence.';

-- 2. Condiciones del interés moratorio según el contrato. Cada cambio es una fila nueva.
CREATE TABLE loan_moratory_terms (
    id                 BIGSERIAL PRIMARY KEY,
    loan_id            BIGINT       NOT NULL REFERENCES loans(id),
    rate               DECIMAL(9, 6) CHECK (rate >= 0),
    rate_period        VARCHAR(10)  CHECK (rate_period IN ('ANNUAL', 'MONTHLY', 'DAILY')),
    day_basis          SMALLINT     CHECK (day_basis IN (30, 360, 365)),
    rounding           VARCHAR(10)  CHECK (rounding IN ('HALF_UP', 'HALF_EVEN', 'DOWN')),
    accrual_start      DATE,
    contract_reference VARCHAR(200),
    created_by         UUID         NOT NULL,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_moratory_terms_loan ON loan_moratory_terms(loan_id, id DESC);

-- 3. Devoluciones y reembolsos con autorización de una segunda persona.
CREATE TABLE loan_adjustments (
    id            BIGSERIAL PRIMARY KEY,
    loan_id       BIGINT         NOT NULL REFERENCES loans(id),
    payment_id    BIGINT         REFERENCES payments(id),
    type          VARCHAR(20)    NOT NULL CHECK (type IN ('PAYMENT_REFUND', 'ADVANCE_RETURN')),
    amount        DECIMAL(15, 2) NOT NULL CHECK (amount > 0),
    reason        VARCHAR(500)   NOT NULL,
    status        VARCHAR(12)    NOT NULL CHECK (status IN ('REQUESTED', 'AUTHORIZED', 'EXECUTED', 'REJECTED')),
    requested_by  UUID,          -- NULL: lo detectó el sistema (aviso de la pasarela)
    requested_at  TIMESTAMP      NOT NULL,
    authorized_by UUID,
    authorized_at TIMESTAMP,
    executed_by   UUID,
    executed_at   TIMESTAMP,
    reference     VARCHAR(200),  -- comprobante con el que se concilia la devolución
    closing_note  VARCHAR(500),
    CONSTRAINT adjustment_two_people CHECK (authorized_by IS NULL OR authorized_by IS DISTINCT FROM requested_by),
    CONSTRAINT adjustment_executed_complete CHECK (status <> 'EXECUTED'
        OR (authorized_by IS NOT NULL AND executed_by IS NOT NULL AND reference IS NOT NULL)),
    CONSTRAINT adjustment_refund_has_payment CHECK (type <> 'PAYMENT_REFUND' OR payment_id IS NOT NULL)
);
CREATE INDEX idx_adjustments_loan ON loan_adjustments(loan_id);

-- 4. Historial de movimientos: solo se agrega. Explica y permite reconstruir cada saldo.
CREATE TABLE loan_movements (
    id                 BIGSERIAL PRIMARY KEY,
    loan_id            BIGINT         NOT NULL REFERENCES loans(id),
    payment_id         BIGINT         REFERENCES payments(id),
    adjustment_id      BIGINT         REFERENCES loan_adjustments(id),
    -- OPENING: saldo de apertura; RECEIPT: dinero recibido; APPLICATION: aplicado; REVERSAL: aplicación deshecha;
    -- REFUND: dinero devuelto
    kind               VARCHAR(12)    NOT NULL CHECK (kind IN ('OPENING', 'RECEIPT', 'APPLICATION', 'REVERSAL', 'REFUND')),
    -- BALANCE: abono al saldo sin desglose (préstamo sin calendario de cuotas)
    concept            VARCHAR(10)    CHECK (concept IN ('INTEREST', 'MORATORY', 'PRINCIPAL', 'BALANCE')),
    -- DUE: obligación exigible; ADVANCE: pago adelantado; PREPAYMENT: pago anticipado (liquidación)
    allocation         VARCHAR(12)    CHECK (allocation IN ('DUE', 'ADVANCE', 'PREPAYMENT')),
    installment_number INTEGER,
    amount             DECIMAL(15, 2) NOT NULL,
    effective_date     DATE           NOT NULL,
    created_by         UUID,
    created_at         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT movement_sign CHECK (kind = 'OPENING'
        OR (kind IN ('RECEIPT', 'APPLICATION') AND amount > 0)
        OR (kind IN ('REVERSAL', 'REFUND') AND amount < 0)),
    CONSTRAINT movement_concept CHECK ((kind IN ('RECEIPT', 'REFUND')) = (concept IS NULL)),
    CONSTRAINT movement_installment CHECK (concept IS NULL OR (concept = 'BALANCE') = (installment_number IS NULL))
);
CREATE INDEX idx_movements_loan ON loan_movements(loan_id, id);
CREATE INDEX idx_movements_payment ON loan_movements(payment_id) WHERE payment_id IS NOT NULL;
-- El dinero de un pago entra una sola vez
CREATE UNIQUE INDEX uk_movements_receipt ON loan_movements(payment_id) WHERE kind = 'RECEIPT';

-- 5. Detalle de cada cálculo de interés moratorio con el que se cobró.
CREATE TABLE moratory_calculations (
    id                 BIGSERIAL PRIMARY KEY,
    loan_id            BIGINT         NOT NULL REFERENCES loans(id),
    payment_id         BIGINT         NOT NULL REFERENCES payments(id),
    terms_id           BIGINT         NOT NULL REFERENCES loan_moratory_terms(id),
    installment_number INTEGER        NOT NULL,
    from_date          DATE           NOT NULL,
    to_date            DATE           NOT NULL,
    days               INTEGER        NOT NULL,
    base_principal     DECIMAL(15, 2) NOT NULL,
    amount             DECIMAL(19, 6) NOT NULL, -- tramo sin redondear
    installment_total  DECIMAL(15, 2) NOT NULL, -- acumulado redondeado de la cuota
    charged            DECIMAL(15, 2) NOT NULL, -- cobrado con este pago
    created_at         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_moratory_calculations_loan ON moratory_calculations(loan_id);

CREATE FUNCTION forbid_financial_history_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'El historial financiero no se modifica ni se borra (%)', TG_TABLE_NAME;
END $$;

CREATE TRIGGER loan_movements_append_only BEFORE UPDATE OR DELETE ON loan_movements
    FOR EACH ROW EXECUTE FUNCTION forbid_financial_history_change();
CREATE TRIGGER loan_moratory_terms_append_only BEFORE UPDATE OR DELETE ON loan_moratory_terms
    FOR EACH ROW EXECUTE FUNCTION forbid_financial_history_change();
CREATE TRIGGER moratory_calculations_append_only BEFORE UPDATE OR DELETE ON moratory_calculations
    FOR EACH ROW EXECUTE FUNCTION forbid_financial_history_change();

-- 6. Apertura del historial con lo que cada préstamo YA tenía como pagado. Solo escribe en la tabla nueva.
--    No crea cuotas ni pagos: lo que no esté repartido en cuotas queda como abono al saldo sin desglose.
INSERT INTO loan_movements (loan_id, kind, concept, installment_number, amount, effective_date)
SELECT loan_id, 'OPENING', 'INTEREST', payment_number, LEAST(paid_amount, interest_amount),
       COALESCE(payment_date, CURRENT_DATE)
  FROM payment_schedules
 WHERE LEAST(COALESCE(paid_amount, 0), COALESCE(interest_amount, 0)) > 0;

INSERT INTO loan_movements (loan_id, kind, concept, installment_number, amount, effective_date)
SELECT loan_id, 'OPENING', 'PRINCIPAL', payment_number, paid_amount - LEAST(paid_amount, COALESCE(interest_amount, 0)),
       COALESCE(payment_date, CURRENT_DATE)
  FROM payment_schedules
 WHERE COALESCE(paid_amount, 0) - LEAST(COALESCE(paid_amount, 0), COALESCE(interest_amount, 0)) > 0;

INSERT INTO loan_movements (loan_id, kind, concept, amount, effective_date)
SELECT l.id, 'OPENING', 'BALANCE', l.paid_amount - COALESCE(s.paid, 0), CURRENT_DATE
  FROM loans l
  LEFT JOIN (SELECT loan_id, SUM(COALESCE(paid_amount, 0)) AS paid FROM payment_schedules GROUP BY loan_id) s
    ON s.loan_id = l.id
 WHERE l.paid_amount - COALESCE(s.paid, 0) <> 0;
