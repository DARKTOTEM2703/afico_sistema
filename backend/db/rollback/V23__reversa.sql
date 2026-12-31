-- Reversa de V23. Pierde el dato capturado de quién entregó cada devolución.
ALTER TABLE loan_adjustments DROP COLUMN cash_delivered_by;
DELETE FROM flyway_schema_history WHERE version = '23';
