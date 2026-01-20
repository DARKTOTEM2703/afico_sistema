-- V3: Crear tabla amortization_schedules como alias de amortization_schedule
-- Esto soluciona diferencias de nombres entre migraciones y entidades JPA
CREATE TABLE IF NOT EXISTS amortization_schedules (LIKE amortization_schedule INCLUDING ALL);
