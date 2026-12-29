package com.afico.infrastructure.security;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Cuenta peticiones por IP y minuto en la base, para que el límite valga igual con una o con varias instancias. */
@Component
@RequiredArgsConstructor
public class RequestCounter {

    private final JdbcTemplate jdbc;

    /** @return peticiones de esa IP en el minuto en curso, incluida esta */
    public int increment(String clientIp) {
        Integer hits = jdbc.queryForObject("""
                INSERT INTO request_counters AS counter (client_ip, window_start, hits)
                VALUES (left(?, 64), date_trunc('minute', now()), 1)
                ON CONFLICT (client_ip, window_start) DO UPDATE SET hits = counter.hits + 1
                RETURNING hits""", Integer.class, clientIp);
        return hits == null ? 0 : hits;
    }

    @Scheduled(fixedRate = 300_000)
    public void deleteOldWindows() {
        jdbc.update("DELETE FROM request_counters WHERE window_start < now() - interval '2 minutes'");
    }
}
