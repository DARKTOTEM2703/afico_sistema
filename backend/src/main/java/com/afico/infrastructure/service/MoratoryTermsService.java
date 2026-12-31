package com.afico.infrastructure.service;

import com.afico.application.port.out.LedgerPort;
import com.afico.application.usecase.LoanAccounts;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.MoratoryTimeline;
import com.afico.domain.service.LoanLedger;
import com.afico.domain.service.MoratoryInterest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Cambios de las condiciones de mora. Cada uno rige desde su fecha efectiva (hoy o después) y queda en la
 * auditoría. Los que reducen lo que se debe, o corrigen hacia atrás, exigen motivo y que otra persona autorice.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class MoratoryTermsService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    /**
     * @param terms         las condiciones propuestas, sin fecha efectiva
     * @param effectiveFrom null: hoy
     * @param retroactive   corrección hacia atrás: permite una fecha anterior a hoy
     */
    public record Proposal(MoratoryTerms terms, LocalDate effectiveFrom, boolean retroactive, String reason) {
    }

    /** @param mine true si quien consulta lo pidió (no puede autorizarlo) */
    public record Change(Long id, BigDecimal rate, String ratePeriod, Integer dayBasis, String rounding,
                         LocalDate accrualStart, String contractReference, LocalDate effectiveFrom,
                         boolean retroactive, boolean reduces, String reason, BigDecimal moratoryBefore,
                         BigDecimal moratoryAfter, String status, String requestedBy, LocalDateTime requestedAt,
                         String decidedBy, LocalDateTime decidedAt, String closingNote, boolean mine) {
    }

    private final LoanAccounts accounts;
    private final LedgerPort ledgers;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    /** @return true si el cambio ya rige; false si quedó pendiente de que otra persona lo autorice */
    public boolean propose(Long loanId, Proposal proposal, UUID user) {
        LoanLedger ledger = accounts.lock(loanId, user);
        LocalDate today = accounts.today();
        if (pending(loanId, user) != null) {
            throw new BusinessRuleException("Ya hay un cambio de condiciones de mora pendiente: autorícelo o rechácelo");
        }
        LocalDate effective = proposal.effectiveFrom() != null ? proposal.effectiveFrom() : today;
        if (proposal.retroactive() && proposal.effectiveFrom() == null) {
            throw new BusinessRuleException("Indique desde qué fecha aplica la corrección");
        }
        boolean retroactive = proposal.retroactive() && effective.isBefore(today);
        if (!retroactive && effective.isBefore(today)) {
            throw new BusinessRuleException("La fecha efectiva no puede ser anterior a hoy. Para corregir hacia atrás "
                    + "solicite una corrección, que autoriza otra persona");
        }
        MoratoryTerms candidate = dated(proposal.terms(), effective);
        MoratoryTimeline proposed = ledger.timeline().with(candidate);

        ledger.applyDueAdvance(today);
        boolean reduces = reduces(ledger, proposed, today);
        String reason = proposal.reason() == null || proposal.reason().isBlank() ? null : proposal.reason().trim();
        if ((retroactive || reduces) && reason == null) {
            throw new BusinessRuleException("Indique el motivo: este cambio "
                    + (reduces ? "reduce lo que se debe" : "corrige hacia atrás") + " y lo debe autorizar otra persona");
        }

        long id = jdbc.queryForObject("""
                INSERT INTO moratory_terms_changes (loan_id, rate, rate_period, day_basis, rounding, accrual_start,
                    contract_reference, effective_from, retroactive, reduces, reason, moratory_before,
                    moratory_after, status, requested_by, requested_at)
                VALUES (:loan, :rate, :period, :basis, :rounding, :start, :reference, :effective, :retroactive,
                    :reduces, :reason, :before, :after, 'REQUESTED', :user, :now)
                RETURNING id""",
                new MapSqlParameterSource()
                        .addValue("loan", loanId)
                        .addValue("rate", candidate.rate(), Types.NUMERIC)
                        .addValue("period", name(candidate.ratePeriod()), Types.VARCHAR)
                        .addValue("basis", candidate.dayBasis(), Types.SMALLINT)
                        .addValue("rounding", name(candidate.rounding()), Types.VARCHAR)
                        .addValue("start", candidate.accrualStart(), Types.DATE)
                        .addValue("reference", candidate.contractReference(), Types.VARCHAR)
                        .addValue("effective", effective)
                        .addValue("retroactive", retroactive)
                        .addValue("reduces", reduces)
                        .addValue("reason", reason, Types.VARCHAR)
                        .addValue("before", ledger.moratoryDue(today))
                        .addValue("after", due(ledger, proposed, today))
                        .addValue("user", user, Types.OTHER)
                        .addValue("now", LocalDateTime.now(clock)), Long.class);
        if (retroactive || reduces) {
            log.info("Cambio de mora pendiente de autorización: préstamo={} cambio={}", loanId, id);
            return false;
        }
        apply(loanId, id, candidate, null, user);
        return true;
    }

    public void authorize(Long loanId, Long changeId, UUID user) {
        accounts.lock(loanId, user);
        Change change = requested(loanId, changeId, user);
        if (change.mine()) {
            throw new BusinessRuleException("El cambio lo debe autorizar una persona distinta a quien lo pidió");
        }
        LocalDate today = accounts.today();
        // Solo una corrección autorizada puede regir antes de hoy
        LocalDate effective = !change.retroactive() && change.effectiveFrom().isBefore(today)
                ? today : change.effectiveFrom();
        apply(loanId, changeId, new MoratoryTerms(null, change.rate(),
                value(change.ratePeriod(), MoratoryTerms.RatePeriod::valueOf), change.dayBasis(),
                value(change.rounding(), MoratoryTerms.Rounding::valueOf), change.accrualStart(),
                change.contractReference(), effective), user, user);
    }

    public void reject(Long loanId, Long changeId, UUID user, String note) {
        accounts.lock(loanId, user);
        requested(loanId, changeId, user);
        jdbc.update("""
                UPDATE moratory_terms_changes SET status = 'REJECTED', decided_by = :user, decided_at = :now,
                       closing_note = :note WHERE id = :id""",
                new MapSqlParameterSource().addValue("id", changeId).addValue("user", user, Types.OTHER)
                        .addValue("now", LocalDateTime.now(clock)).addValue("note", note, Types.VARCHAR));
    }

    /** Auditoría del préstamo, lo más reciente primero. */
    @Transactional(readOnly = true)
    public List<Change> changes(Long loanId, UUID me) {
        return query("c.loan_id = :loan ORDER BY c.id DESC", Map.of("loan", loanId), me);
    }

    @Transactional(readOnly = true)
    public Change pending(Long loanId, UUID me) {
        return query("c.loan_id = :loan AND c.status = 'REQUESTED'", Map.of("loan", loanId), me).stream()
                .findFirst().orElse(null);
    }

    private Change requested(Long loanId, Long changeId, UUID me) {
        Change change = query("c.loan_id = :loan AND c.id = :id", Map.of("loan", loanId, "id", changeId), me).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
        if (!"REQUESTED".equals(change.status())) {
            throw new BusinessRuleException("La solicitud ya está cerrada");
        }
        return change;
    }

    /** Registra las condiciones, cierra la solicitud y vuelve a evaluar el préstamo con ellas. */
    private void apply(Long loanId, Long changeId, MoratoryTerms terms, UUID authorizedBy, UUID actor) {
        long termsId = ledgers.saveTerms(loanId, terms, actor);
        jdbc.update("""
                UPDATE moratory_terms_changes SET status = 'APPLIED', decided_by = :by, decided_at = :now,
                       effective_from = :effective, terms_id = :terms WHERE id = :id""",
                new MapSqlParameterSource().addValue("id", changeId).addValue("by", authorizedBy, Types.OTHER)
                        .addValue("now", authorizedBy == null ? null : LocalDateTime.now(clock), Types.TIMESTAMP)
                        .addValue("effective", terms.effectiveFrom()).addValue("terms", termsId));
        LoanLedger ledger = accounts.lock(loanId, actor);
        ledger.reassess(accounts.today());
        accounts.save(ledger);
        log.info("Condiciones de mora registradas: préstamo={} rigen desde={} completas={}", loanId,
                terms.effectiveFrom(), terms.complete());
    }

    /**
     * ¿Con las condiciones propuestas se debería menos en alguna fecha, de hoy en adelante? Se compara hoy, en cada
     * cambio de condiciones y un año después del último vencimiento.
     */
    private boolean reduces(LoanLedger ledger, MoratoryTimeline proposed, LocalDate today) {
        if (!ledger.loan().acceptsPayments()) {
            return false;
        }
        LocalDate horizon = ledger.loan().getSchedule().stream().map(AmortizationSchedule::getDueDate)
                .reduce(today, (a, b) -> b.isAfter(a) ? b : a).plusDays(365);
        TreeSet<LocalDate> dates = new TreeSet<>(List.of(today, horizon));
        for (LocalDate boundary : proposed.boundaries()) {
            dates.add(boundary);
            dates.add(boundary.minusDays(1));
        }
        return dates.tailSet(today).stream()
                .anyMatch(date -> due(ledger, proposed, date).compareTo(due(ledger, ledger.timeline(), date)) < 0);
    }

    private static BigDecimal due(LoanLedger ledger, MoratoryTimeline timeline, LocalDate on) {
        if (!ledger.loan().acceptsPayments()) {
            return ZERO;
        }
        return ledger.loan().getSchedule().stream()
                .map(i -> MoratoryInterest.due(i, ledger.movements(), timeline, on))
                .reduce(ZERO, BigDecimal::add);
    }

    private List<Change> query(String where, Map<String, ?> params, UUID me) {
        RowMapper<Change> mapper = (rs, row) -> change(rs, me);
        return jdbc.query("""
                SELECT c.*, r.full_name AS requester, d.full_name AS decider FROM moratory_terms_changes c
                  LEFT JOIN users r ON r.user_id = c.requested_by
                  LEFT JOIN users d ON d.user_id = c.decided_by
                 WHERE """ + " " + where, params, mapper);
    }

    private static Change change(ResultSet rs, UUID me) throws SQLException {
        return new Change(rs.getLong("id"), rs.getBigDecimal("rate"), rs.getString("rate_period"),
                rs.getObject("day_basis", Integer.class), rs.getString("rounding"),
                rs.getObject("accrual_start", LocalDate.class), rs.getString("contract_reference"),
                rs.getObject("effective_from", LocalDate.class), rs.getBoolean("retroactive"),
                rs.getBoolean("reduces"), rs.getString("reason"), rs.getBigDecimal("moratory_before"),
                rs.getBigDecimal("moratory_after"), rs.getString("status"), rs.getString("requester"),
                rs.getObject("requested_at", LocalDateTime.class), rs.getString("decider"),
                rs.getObject("decided_at", LocalDateTime.class), rs.getString("closing_note"),
                me.equals(rs.getObject("requested_by", UUID.class)));
    }

    private static MoratoryTerms dated(MoratoryTerms t, LocalDate effective) {
        return new MoratoryTerms(null, t.rate(), t.ratePeriod(), t.dayBasis(), t.rounding(), t.accrualStart(),
                t.contractReference(), effective);
    }

    private static <T> T value(String text, java.util.function.Function<String, T> parser) {
        return text == null ? null : parser.apply(text);
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
