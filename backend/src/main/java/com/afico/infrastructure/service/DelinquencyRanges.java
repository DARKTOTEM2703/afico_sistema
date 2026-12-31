package com.afico.infrastructure.service;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.service.DelinquencyPolicy.Ranges;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** Rangos del semáforo que captura el administrador. Cada cambio es una fila nueva. */
@Service
@RequiredArgsConstructor
public class DelinquencyRanges {

    private final JdbcTemplate jdbc;

    public Ranges current() {
        List<Ranges> latest = jdbc.query(
                "SELECT recent_max_days, follow_up_max_days FROM delinquency_ranges ORDER BY id DESC LIMIT 1",
                (rs, row) -> new Ranges(rs.getInt(1), rs.getInt(2)));
        return latest.isEmpty() ? Ranges.DEFAULT : latest.get(0);
    }

    public Ranges save(Ranges ranges, UUID user) {
        if (ranges.recentMaxDays() < 1 || ranges.followUpMaxDays() <= ranges.recentMaxDays()
                || ranges.followUpMaxDays() > 3650) {
            throw new BusinessRuleException("El primer rango debe ser de al menos 1 día y el segundo mayor que el primero");
        }
        jdbc.update("INSERT INTO delinquency_ranges (recent_max_days, follow_up_max_days, changed_by) VALUES (?, ?, ?)",
                ranges.recentMaxDays(), ranges.followUpMaxDays(), user);
        return ranges;
    }
}
