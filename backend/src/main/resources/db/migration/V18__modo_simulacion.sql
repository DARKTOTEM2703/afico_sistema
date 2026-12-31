-- V18: todo movimiento de dinero queda marcado como simulado, gastos estimados y condonación de mora.
-- Solo AGREGA columnas, una tabla y valores permitidos. Reversa: backend/db/rollback/V18__reversa.sql
--
-- La restricción CHECK (simulated) es el segundo candado: la base rechaza cualquier registro "real".
-- Habilitar producción exigiría, además de código nuevo, otra migración revisada y autorizada por el dueño.
ALTER TABLE loans            ADD COLUMN simulated BOOLEAN NOT NULL DEFAULT TRUE CONSTRAINT loans_only_simulated CHECK (simulated);
ALTER TABLE payments         ADD COLUMN simulated BOOLEAN NOT NULL DEFAULT TRUE CONSTRAINT payments_only_simulated CHECK (simulated);
ALTER TABLE loan_movements   ADD COLUMN simulated BOOLEAN NOT NULL DEFAULT TRUE CONSTRAINT movements_only_simulated CHECK (simulated);
ALTER TABLE loan_adjustments ADD COLUMN simulated BOOLEAN NOT NULL DEFAULT TRUE CONSTRAINT adjustments_only_simulated CHECK (simulated);

-- Condonación de interés moratorio: no entra ni sale dinero
ALTER TABLE loan_adjustments DROP CONSTRAINT loan_adjustments_type_check;
ALTER TABLE loan_adjustments ADD CONSTRAINT loan_adjustments_type_check
    CHECK (type IN ('PAYMENT_REFUND', 'ADVANCE_RETURN', 'MORATORY_WAIVER'));
ALTER TABLE loan_movements DROP CONSTRAINT loan_movements_kind_check;
ALTER TABLE loan_movements ADD CONSTRAINT loan_movements_kind_check
    CHECK (kind IN ('OPENING', 'RECEIPT', 'APPLICATION', 'REVERSAL', 'REFUND', 'WAIVER'));
ALTER TABLE loan_movements DROP CONSTRAINT movement_sign;
ALTER TABLE loan_movements ADD CONSTRAINT movement_sign CHECK (kind = 'OPENING'
    OR (kind IN ('RECEIPT', 'APPLICATION', 'WAIVER') AND amount > 0)
    OR (kind IN ('REVERSAL', 'REFUND') AND amount < 0));

-- Gastos estimados: NEGOCIO (operar los préstamos) y TECNICO (sostener el software) se mantienen aparte
CREATE TABLE estimated_expenses (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(120)   NOT NULL,
    category       VARCHAR(10)    NOT NULL CHECK (category IN ('NEGOCIO', 'TECNICO')),
    monthly_amount DECIMAL(15, 2) NOT NULL CHECK (monthly_amount >= 0),
    created_by     UUID           NOT NULL,
    created_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    removed_by     UUID,
    removed_at     TIMESTAMP
);
