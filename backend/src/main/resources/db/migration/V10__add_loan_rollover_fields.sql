-- V4: Add rollover/end date fields for RN-03 refinancing
ALTER TABLE loans ADD COLUMN IF NOT EXISTS end_date DATE;
ALTER TABLE loans ADD COLUMN IF NOT EXISTS rollover_balance DECIMAL(12,2);
ALTER TABLE loans ADD COLUMN IF NOT EXISTS rollover_date DATE;
