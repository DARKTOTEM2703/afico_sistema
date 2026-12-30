-- Reversa de V17. Flyway no la ejecuta: se corre a mano.
--
-- ANTES: (1) respaldar la base (branch de Neon o pg_dump); (2) detener la API;
-- (3) exportar loan_movements, loan_adjustments, loan_moratory_terms y moratory_calculations:
--     al borrarlas se pierde el historial nuevo (la tabla payments se conserva completa).
-- DESPUÉS: desplegar la versión anterior de la aplicación.

BEGIN;

-- El saldo a favor vuelve a las cuotas, como lo registraba la versión anterior; así no aparece atraso
-- teniendo dinero del cliente.
WITH ordered AS (
    SELECT s.id,
           s.expected_amount - COALESCE(s.paid_amount, 0) AS pending,
           COALESCE(SUM(s.expected_amount - COALESCE(s.paid_amount, 0))
                    OVER (PARTITION BY s.loan_id ORDER BY s.payment_number
                          ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING), 0) AS before,
           l.advance_amount AS advance
      FROM payment_schedules s
      JOIN loans l ON l.id = s.loan_id
     WHERE l.advance_amount > 0 AND l.status IN ('ACTIVE', 'OVERDUE', 'DEFAULTED')
)
UPDATE payment_schedules s
   SET paid_amount = COALESCE(s.paid_amount, 0) + LEAST(o.pending, o.advance - o.before),
       status = CASE WHEN o.advance - o.before >= o.pending THEN 'PAID' ELSE 'PARTIAL' END
  FROM ordered o
 WHERE o.id = s.id AND o.pending > 0 AND o.advance > o.before;

UPDATE loans l
   SET next_payment_date = (SELECT MIN(s.due_date) FROM payment_schedules s
                             WHERE s.loan_id = l.id AND s.status <> 'PAID')
 WHERE l.advance_amount > 0 AND EXISTS (SELECT 1 FROM payment_schedules s WHERE s.loan_id = l.id);

DROP TABLE moratory_calculations, loan_movements, loan_adjustments, loan_moratory_terms;
DROP FUNCTION forbid_financial_history_change();

ALTER TABLE loans
    DROP COLUMN advance_amount,
    DROP COLUMN advance_consent_reference,
    DROP COLUMN advance_consent_recorded_by,
    DROP COLUMN advance_consent_recorded_at;

DELETE FROM flyway_schema_history WHERE version = '17';

COMMIT;
