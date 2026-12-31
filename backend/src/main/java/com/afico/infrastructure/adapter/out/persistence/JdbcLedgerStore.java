package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.LedgerPort;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.MoratoryTimeline;
import com.afico.domain.model.Movement;
import com.afico.domain.service.LoanLedger;
import com.afico.domain.service.MoratoryInterest;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class JdbcLedgerStore implements LedgerPort {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public List<Movement> movements(Long loanId) {
        return movements(List.of(loanId)).getOrDefault(loanId, List.of());
    }

    @Override
    public Map<Long, List<Movement>> movements(Collection<Long> loanIds) {
        if (loanIds.isEmpty()) {
            return Map.of();
        }
        return jdbc.query("SELECT * FROM loan_movements WHERE loan_id IN (:ids) ORDER BY id",
                        Map.of("ids", loanIds), (rs, row) -> movement(rs)).stream()
                .collect(Collectors.groupingBy(Movement::loanId));
    }

    @Override
    public void append(List<Movement> movements) {
        for (Movement m : movements) {
            jdbc.update("""
                    INSERT INTO loan_movements (loan_id, payment_id, adjustment_id, kind, concept, allocation,
                                                installment_number, amount, effective_date, created_by)
                    VALUES (:loan, :payment, :adjustment, :kind, :concept, :allocation, :installment, :amount,
                            :date, :actor)""",
                    new MapSqlParameterSource()
                            .addValue("loan", m.loanId())
                            .addValue("payment", m.paymentId(), Types.BIGINT)
                            .addValue("adjustment", m.adjustmentId(), Types.BIGINT)
                            .addValue("kind", m.kind().name())
                            .addValue("concept", name(m.concept()), Types.VARCHAR)
                            .addValue("allocation", name(m.allocation()), Types.VARCHAR)
                            .addValue("installment", m.installment(), Types.INTEGER)
                            .addValue("amount", m.amount())
                            .addValue("date", m.date())
                            .addValue("actor", m.actor(), Types.OTHER));
        }
    }

    @Override
    public MoratoryTimeline terms(Long loanId) {
        return terms(List.of(loanId)).getOrDefault(loanId, MoratoryTimeline.NONE);
    }

    @Override
    public Map<Long, MoratoryTimeline> terms(Collection<Long> loanIds) {
        if (loanIds.isEmpty()) {
            return Map.of();
        }
        record Row(Long loanId, MoratoryTerms terms) {
        }
        RowMapper<Row> mapper = (rs, row) -> new Row(rs.getLong("loan_id"), new MoratoryTerms(
                rs.getLong("id"), rs.getBigDecimal("rate"),
                value(rs.getString("rate_period"), MoratoryTerms.RatePeriod::valueOf),
                rs.getObject("day_basis", Integer.class),
                value(rs.getString("rounding"), MoratoryTerms.Rounding::valueOf),
                rs.getObject("accrual_start", LocalDate.class), rs.getString("contract_reference"),
                rs.getObject("effective_from", LocalDate.class)));
        return jdbc.query("SELECT * FROM loan_moratory_terms WHERE loan_id IN (:ids) ORDER BY id",
                        Map.of("ids", loanIds), mapper).stream()
                .collect(Collectors.groupingBy(Row::loanId, Collectors.collectingAndThen(Collectors.toList(),
                        rows -> new MoratoryTimeline(rows.stream().map(Row::terms).toList()))));
    }

    @Override
    public long saveTerms(Long loanId, MoratoryTerms terms, UUID actor) {
        return jdbc.queryForObject("""
                INSERT INTO loan_moratory_terms (loan_id, rate, rate_period, day_basis, rounding, accrual_start,
                                                 contract_reference, effective_from, created_by)
                VALUES (:loan, :rate, :period, :basis, :rounding, :start, :reference, :effective, :actor)
                RETURNING id""",
                new MapSqlParameterSource()
                        .addValue("loan", loanId)
                        .addValue("rate", terms.rate(), Types.NUMERIC)
                        .addValue("period", name(terms.ratePeriod()), Types.VARCHAR)
                        .addValue("basis", terms.dayBasis(), Types.SMALLINT)
                        .addValue("rounding", name(terms.rounding()), Types.VARCHAR)
                        .addValue("start", terms.accrualStart(), Types.DATE)
                        .addValue("reference", terms.contractReference(), Types.VARCHAR)
                        .addValue("effective", terms.effectiveFrom(), Types.DATE)
                        .addValue("actor", actor, Types.OTHER), Long.class);
    }

    @Override
    public void saveCharges(Long loanId, List<LoanLedger.Charge> charges) {
        for (LoanLedger.Charge charge : charges) {
            for (MoratoryInterest.Segment segment : charge.accrual().segments()) {
                jdbc.update("""
                        INSERT INTO moratory_calculations (loan_id, payment_id, terms_id, installment_number,
                            from_date, to_date, days, base_principal, amount, installment_total, charged)
                        VALUES (:loan, :payment, :terms, :installment, :from, :to, :days, :base, :amount, :total,
                                :charged)""",
                        new MapSqlParameterSource()
                                .addValue("loan", loanId)
                                .addValue("payment", charge.paymentId())
                                .addValue("terms", segment.terms().id())
                                .addValue("installment", charge.accrual().installment())
                                .addValue("from", segment.from())
                                .addValue("to", segment.to())
                                .addValue("days", segment.days())
                                .addValue("base", segment.principal())
                                .addValue("amount", segment.amount())
                                .addValue("total", charge.accrual().total())
                                .addValue("charged", charge.charged()));
            }
        }
    }

    @Override
    public void saveSettlement(Long loanId, Settlement settlement, UUID actor) {
        jdbc.update("""
                INSERT INTO loan_settlements (loan_id, kind, settled_on, payment_id, new_loan_id, principal,
                    interest_overdue, interest_current, moratory, credit_used, amount, interest_not_charged,
                    created_by)
                VALUES (:loan, :kind, :on, :payment, :newLoan, :principal, :overdue, :current, :moratory, :credit,
                        :amount, :notCharged, :actor)""",
                new MapSqlParameterSource()
                        .addValue("loan", loanId)
                        .addValue("kind", settlement.kind())
                        .addValue("on", settlement.settledOn())
                        .addValue("payment", settlement.paymentId(), Types.BIGINT)
                        .addValue("newLoan", settlement.newLoanId(), Types.BIGINT)
                        .addValue("principal", settlement.principal())
                        .addValue("overdue", settlement.interestOverdue())
                        .addValue("current", settlement.interestCurrent())
                        .addValue("moratory", settlement.moratory())
                        .addValue("credit", settlement.creditUsed())
                        .addValue("amount", settlement.amount())
                        .addValue("notCharged", settlement.interestNotCharged())
                        .addValue("actor", actor, Types.OTHER));
    }

    @Override
    public List<Settlement> settlements(Long loanId) {
        return jdbc.query("SELECT * FROM loan_settlements WHERE loan_id = :loan ORDER BY id", Map.of("loan", loanId),
                (rs, row) -> new Settlement(rs.getString("kind"), rs.getObject("settled_on", LocalDate.class),
                        rs.getObject("payment_id", Long.class), rs.getObject("new_loan_id", Long.class),
                        rs.getBigDecimal("principal"), rs.getBigDecimal("interest_overdue"),
                        rs.getBigDecimal("interest_current"), rs.getBigDecimal("moratory"),
                        rs.getBigDecimal("credit_used"), rs.getBigDecimal("amount"),
                        rs.getBigDecimal("interest_not_charged"),
                        rs.getObject("voided_at", java.time.LocalDateTime.class)));
    }

    @Override
    public void voidSettlements(Long loanId, UUID actor) {
        jdbc.update("""
                UPDATE loan_settlements SET voided_at = CURRENT_TIMESTAMP, voided_by = :actor
                 WHERE loan_id = :loan AND voided_at IS NULL""",
                new MapSqlParameterSource().addValue("loan", loanId).addValue("actor", actor, Types.OTHER));
    }

    @Override
    public List<ChargeLine> charges(Long paymentId) {
        return jdbc.query("""
                SELECT c.*, t.rate, t.rate_period, t.day_basis, t.rounding
                  FROM moratory_calculations c JOIN loan_moratory_terms t ON t.id = c.terms_id
                 WHERE c.payment_id = :payment ORDER BY c.installment_number, c.from_date""",
                Map.of("payment", paymentId), (rs, row) -> new ChargeLine(rs.getInt("installment_number"),
                        rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class),
                        rs.getInt("days"), rs.getBigDecimal("base_principal"), rs.getBigDecimal("amount"),
                        rs.getBigDecimal("installment_total"), rs.getBigDecimal("charged"), rs.getBigDecimal("rate"),
                        rs.getString("rate_period"), rs.getObject("day_basis", Integer.class),
                        rs.getString("rounding")));
    }

    @Override
    public List<Long> loansWithDueAdvance(LocalDate upTo) {
        return jdbc.queryForList("""
                SELECT id FROM loans
                 WHERE advance_amount > 0 AND status IN ('ACTIVE', 'OVERDUE', 'DEFAULTED')
                   AND next_payment_date <= :upTo
                   AND EXISTS (SELECT 1 FROM payment_schedules s WHERE s.loan_id = loans.id)""",
                Map.of("upTo", upTo), Long.class);
    }

    @Override
    public List<Long> loansWithAdvanceAfter(LocalDate date) {
        return jdbc.queryForList("""
                SELECT DISTINCT loan_id FROM loan_movements
                 WHERE allocation = 'ADVANCE' AND effective_date > :date""", Map.of("date", date), Long.class);
    }

    private static Movement movement(ResultSet rs) throws SQLException {
        return new Movement(rs.getLong("id"), rs.getLong("loan_id"),
                rs.getObject("payment_id", Long.class), rs.getObject("adjustment_id", Long.class),
                Movement.Kind.valueOf(rs.getString("kind")),
                value(rs.getString("concept"), Movement.Concept::valueOf),
                value(rs.getString("allocation"), Movement.Allocation::valueOf),
                rs.getObject("installment_number", Integer.class), rs.getBigDecimal("amount"),
                rs.getObject("effective_date", LocalDate.class), rs.getObject("created_by", UUID.class));
    }

    private static <T> T value(String text, Function<String, T> parser) {
        return text == null ? null : parser.apply(text);
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
