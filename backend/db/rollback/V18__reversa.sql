-- Reversa de V18. Se corre a mano, con respaldo previo y la API detenida; después se despliega la versión anterior.
-- Si ya hay condonaciones registradas, NO se puede revertir sin perder historial: el bloque se detiene.
BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM loan_movements WHERE kind = 'WAIVER')
       OR EXISTS (SELECT 1 FROM loan_adjustments WHERE type = 'MORATORY_WAIVER') THEN
        RAISE EXCEPTION 'Hay condonaciones registradas: exporte el historial y decida antes de revertir';
    END IF;
END $$;

ALTER TABLE loan_movements DROP CONSTRAINT movement_sign;
ALTER TABLE loan_movements ADD CONSTRAINT movement_sign CHECK (kind = 'OPENING'
    OR (kind IN ('RECEIPT', 'APPLICATION') AND amount > 0)
    OR (kind IN ('REVERSAL', 'REFUND') AND amount < 0));
ALTER TABLE loan_movements DROP CONSTRAINT loan_movements_kind_check;
ALTER TABLE loan_movements ADD CONSTRAINT loan_movements_kind_check
    CHECK (kind IN ('OPENING', 'RECEIPT', 'APPLICATION', 'REVERSAL', 'REFUND'));
ALTER TABLE loan_adjustments DROP CONSTRAINT loan_adjustments_type_check;
ALTER TABLE loan_adjustments ADD CONSTRAINT loan_adjustments_type_check
    CHECK (type IN ('PAYMENT_REFUND', 'ADVANCE_RETURN'));

ALTER TABLE loans DROP COLUMN simulated;
ALTER TABLE payments DROP COLUMN simulated;
ALTER TABLE loan_movements DROP COLUMN simulated;
ALTER TABLE loan_adjustments DROP COLUMN simulated;
DROP TABLE estimated_expenses;

DELETE FROM flyway_schema_history WHERE version = '18';
COMMIT;
