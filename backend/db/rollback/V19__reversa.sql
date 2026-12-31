-- Reversa de V19. Se corre a mano, con respaldo previo y la API detenida; después se despliega la versión anterior.
-- La versión anterior calcula con cargo fijo: si ya hay préstamos sobre saldos, el bloque se detiene.
BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM loans WHERE interest_method = 'AMORTIZED') THEN
        RAISE EXCEPTION 'Hay préstamos calculados sobre saldos: decida qué hacer con ellos antes de revertir';
    END IF;
END $$;

UPDATE loans SET payment_status = 'MUY_ATRASADO' WHERE payment_status = 'PROLONGADO';
ALTER TABLE loans DROP CONSTRAINT loans_payment_status_check;
ALTER TABLE loans ADD CONSTRAINT loans_payment_status_check
    CHECK (payment_status IN ('AL_CORRIENTE', 'ATRASADO', 'MUY_ATRASADO'));

ALTER TABLE loans DROP COLUMN interest_method;
ALTER TABLE loans DROP COLUMN term_months;
ALTER TABLE loans DROP COLUMN granted_on;
DROP TABLE simulation_date_changes;
DROP TABLE delinquency_ranges;

DELETE FROM flyway_schema_history WHERE version = '19';
COMMIT;
