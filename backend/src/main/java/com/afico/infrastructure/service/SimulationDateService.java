package com.afico.infrastructure.service;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.port.out.LedgerPort;
import com.afico.application.usecase.LoanAccounts;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.service.LoanLedger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Adelanta la fecha de negocio o regresa a la real. Cada cambio queda registrado. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class SimulationDateService {

    private static final int MAX_YEARS = 5;

    /** @param futurePayments pagos fechados después de la fecha real: se conservan al regresar */
    public record State(LocalDate realDate, LocalDate businessDate, boolean simulated, long futurePayments) {
    }

    private final Clock clock;
    private final BusinessCalendar calendar;
    private final JdbcTemplate jdbc;
    private final LedgerPort ledgers;
    private final LoanAccounts accounts;

    @Transactional(readOnly = true)
    public State state() {
        LocalDate real = LocalDate.now(clock);
        LocalDate business = calendar.today();
        Long future = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payments WHERE status = 'COMPLETED' AND payment_date >= ?", Long.class,
                real.plusDays(1).atStartOfDay());
        return new State(real, business, !business.equals(real), future == null ? 0 : future);
    }

    /** @param date null regresa a la fecha real */
    public State moveTo(LocalDate date, UUID user) {
        LocalDate real = LocalDate.now(clock);
        LocalDate target = date == null ? real : date;
        if (target.isBefore(real) || target.isAfter(real.plusYears(MAX_YEARS))) {
            throw new BusinessRuleException("La fecha simulada va de hoy (" + real + ") a " + MAX_YEARS
                    + " años adelante");
        }
        LocalDate previous = calendar.today();
        jdbc.update("INSERT INTO simulation_date_changes (offset_days, changed_by) VALUES (?, ?)",
                (int) ChronoUnit.DAYS.between(real, target), user);
        if (target.isBefore(previous)) {
            for (Long id : ledgers.loansWithAdvanceAfter(target)) {
                LoanLedger ledger = accounts.lock(id, user);
                ledger.undoAdvanceAfter(target);
                ledger.applyDueAdvance(target);
                if (!ledger.added().isEmpty()) {
                    accounts.save(ledger);
                }
            }
        }
        log.info("Fecha de negocio simulada: {} (real {})", target, real);
        return state();
    }
}
