-- Límites compartidos entre instancias de la API: antes vivían en la memoria de cada una.

-- 1. Peticiones por IP y minuto. UNLOGGED: son contadores de segundos de vida, perderlos en una caída no importa.
CREATE UNLOGGED TABLE request_counters (
    client_ip    VARCHAR(64) NOT NULL,
    window_start TIMESTAMPTZ NOT NULL,
    hits         INTEGER     NOT NULL,
    PRIMARY KEY (client_ip, window_start)
);
CREATE INDEX idx_request_counters_window ON request_counters(window_start);

-- 2. Resúmenes con IA generados por día (cada uno tiene costo).
CREATE TABLE ai_daily_usage (
    usage_day DATE    PRIMARY KEY,
    used      INTEGER NOT NULL
);

-- 3. Último resumen y turno para generarlo: una sola fila.
CREATE TABLE ai_summary_state (
    id               SMALLINT PRIMARY KEY CHECK (id = 1),
    figures          TEXT,
    summary          TEXT,
    generating_until TIMESTAMPTZ
);
INSERT INTO ai_summary_state (id) VALUES (1);
