package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.SummaryStorePort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcSummaryStore implements SummaryStorePort {

    private final JdbcTemplate jdbc;

    /** El turno caduca solo: si la instancia muere a media generación, no queda bloqueado para siempre. */
    @Override
    public boolean tryStart() {
        return jdbc.update("""
                UPDATE ai_summary_state SET generating_until = now() + interval '3 minutes'
                 WHERE id = 1 AND (generating_until IS NULL OR generating_until < now())""") == 1;
    }

    @Override
    public void finish() {
        jdbc.update("UPDATE ai_summary_state SET generating_until = NULL WHERE id = 1");
    }

    @Override
    public boolean consumeQuota(LocalDate day, int dailyLimit) {
        return dailyLimit > 0 && jdbc.update("""
                INSERT INTO ai_daily_usage AS usage (usage_day, used) VALUES (?, 1)
                ON CONFLICT (usage_day) DO UPDATE SET used = usage.used + 1 WHERE usage.used < ?""",
                day, dailyLimit) == 1;
    }

    @Override
    public Optional<String> findFor(String figures) {
        return jdbc.queryForList("SELECT summary FROM ai_summary_state WHERE id = 1 AND figures = ?",
                String.class, figures).stream().findFirst();
    }

    @Override
    public void save(String figures, String summary) {
        jdbc.update("UPDATE ai_summary_state SET figures = ?, summary = ? WHERE id = 1", figures, summary);
    }
}
