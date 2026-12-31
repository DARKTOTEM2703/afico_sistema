package com.afico.infrastructure.service;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.domain.model.FinancialMode;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Fecha real más los días adelantados por el administrador. Se lee de la base: todas las instancias coinciden. */
@Component
@RequiredArgsConstructor
public class SimulationCalendar implements BusinessCalendar {

    private final Clock clock;
    private final JdbcTemplate jdbc;

    @Override
    public int offsetDays() {
        if (!"SIMULATION".equals(FinancialMode.CURRENT)) {
            return 0;
        }
        List<Integer> latest = jdbc.queryForList(
                "SELECT offset_days FROM simulation_date_changes ORDER BY id DESC LIMIT 1", Integer.class);
        return latest.isEmpty() ? 0 : latest.get(0);
    }

    @Override
    public LocalDate today() {
        return LocalDate.now(clock).plusDays(offsetDays());
    }

    @Override
    public LocalDateTime now() {
        return LocalDateTime.now(clock).plusDays(offsetDays());
    }
}
