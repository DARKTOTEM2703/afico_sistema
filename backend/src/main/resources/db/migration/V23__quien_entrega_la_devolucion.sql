-- V23: en una devolución de pago queda quién entrega el dinero (o si fue error de captura).
-- Aditiva: las solicitudes ya registradas quedan sin el dato.
ALTER TABLE loan_adjustments ADD COLUMN cash_delivered_by VARCHAR(20)
    CONSTRAINT adjustment_cash_delivered_by CHECK (cash_delivered_by IS NULL OR (cash_delivered_by IN ('OFFICE', 'COLLECTOR', 'CAPTURE_ERROR')
        AND type = 'PAYMENT_REFUND'));
