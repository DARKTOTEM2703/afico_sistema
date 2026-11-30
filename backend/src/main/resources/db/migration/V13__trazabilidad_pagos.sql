-- V13: Trazabilidad y sincronizacion de pagos.
-- Recupera campos que el dominio usa y que V6 no tenia, y garantiza que todo
-- pago sea atribuible: a un cobrador (COLLECTOR) o a un proceso automatico (AUTOMATIC).

-- Origen del pago. Los pagos existentes son de cobrador (V6 exigia collector_id).
ALTER TABLE payments ADD COLUMN IF NOT EXISTS payment_source VARCHAR(20) NOT NULL DEFAULT 'COLLECTOR';
ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_payment_source_check;
ALTER TABLE payments ADD CONSTRAINT payments_payment_source_check
    CHECK (payment_source IN ('COLLECTOR', 'AUTOMATIC'));

-- Todo pago de cobrador debe indicar quien lo cobro.
ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_collector_required_check;
ALTER TABLE payments ADD CONSTRAINT payments_collector_required_check
    CHECK (payment_source <> 'COLLECTOR' OR collector_id IS NOT NULL);

-- Campos de sincronizacion y conciliacion
ALTER TABLE payments ADD COLUMN IF NOT EXISTS app_transaction_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE payments ADD COLUMN IF NOT EXISTS is_synced BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS external_reference_id VARCHAR(100);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS metadata JSONB;

-- Un mismo id de transaccion de la app no puede registrarse dos veces (cobros offline reenviados)
CREATE UNIQUE INDEX IF NOT EXISTS uk_payments_app_transaction_id ON payments(app_transaction_id);

-- Un pago externo (p. ej. Mercado Pago) no puede COMPLETARSE dos veces (webhooks repetidos).
-- Solo aplica a COMPLETED: un mismo id externo puede pasar de PENDING a COMPLETED.
CREATE UNIQUE INDEX IF NOT EXISTS uk_payments_source_external_ref
    ON payments(payment_source, external_reference_id)
    WHERE external_reference_id IS NOT NULL AND status = 'COMPLETED';

CREATE INDEX IF NOT EXISTS idx_payments_collector_id ON payments(collector_id) WHERE collector_id IS NOT NULL;

COMMENT ON COLUMN payments.payment_source IS 'COLLECTOR: cobrado por un cobrador (collector_id obligatorio). AUTOMATIC: procesado por el sistema (pasarela, webhook).';
COMMENT ON COLUMN payments.app_transaction_id IS 'UUID generado por la app movil (cobros offline) o por el sistema; evita duplicados al sincronizar.';
