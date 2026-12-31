-- Reversa de V20. Se corre a mano, con respaldo previo y la API detenida; después se despliega la versión anterior.
-- La versión anterior no conoce el interés no cobrado ni las fechas efectivas: si ya hay datos que dependen de
-- ellos, el bloque se detiene para que alguien decida qué hacer. Se pierde la auditoría de cambios de mora.
BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM loans WHERE interest_not_charged > 0) THEN
        RAISE EXCEPTION 'Hay préstamos liquidados o refinanciados sin cobrar interés: decida qué hacer antes de revertir';
    END IF;
    IF EXISTS (SELECT 1 FROM loan_moratory_terms WHERE effective_from IS NOT NULL) THEN
        RAISE EXCEPTION 'Hay condiciones de mora con fecha efectiva: la versión anterior aplicaría la última a todos los días';
    END IF;
END $$;

DROP TABLE moratory_terms_changes;
DROP FUNCTION protect_terms_change_history();
DROP TABLE loan_settlements;
ALTER TABLE loan_moratory_terms DROP COLUMN effective_from;
ALTER TABLE payment_schedules DROP COLUMN interest_not_charged;
ALTER TABLE loans DROP COLUMN interest_not_charged;

DELETE FROM flyway_schema_history WHERE version = '20';
COMMIT;
