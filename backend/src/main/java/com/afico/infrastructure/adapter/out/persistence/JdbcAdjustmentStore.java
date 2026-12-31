package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.AdjustmentPort;
import com.afico.domain.model.LoanAdjustment;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JdbcAdjustmentStore implements AdjustmentPort {

    private static final RowMapper<LoanAdjustment> MAPPER = (rs, row) -> new LoanAdjustment(
            rs.getLong("id"), rs.getLong("loan_id"), rs.getObject("payment_id", Long.class),
            LoanAdjustment.Type.valueOf(rs.getString("type")), rs.getBigDecimal("amount"), rs.getString("reason"),
            LoanAdjustment.Status.valueOf(rs.getString("status")), rs.getObject("requested_by", UUID.class),
            rs.getObject("requested_at", LocalDateTime.class), rs.getObject("authorized_by", UUID.class),
            rs.getObject("authorized_at", LocalDateTime.class), rs.getObject("executed_by", UUID.class),
            rs.getObject("executed_at", LocalDateTime.class), rs.getString("reference"),
            rs.getString("closing_note"), cashSource(rs.getString("cash_delivered_by")));

    private static LoanAdjustment.CashSource cashSource(String value) {
        return value == null ? null : LoanAdjustment.CashSource.valueOf(value);
    }

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public LoanAdjustment save(LoanAdjustment a) {
        MapSqlParameterSource values = new MapSqlParameterSource()
                .addValue("loan", a.loanId())
                .addValue("payment", a.paymentId(), Types.BIGINT)
                .addValue("type", a.type().name())
                .addValue("amount", a.amount())
                .addValue("reason", a.reason())
                .addValue("status", a.status().name())
                .addValue("requestedBy", a.requestedBy(), Types.OTHER)
                .addValue("requestedAt", a.requestedAt())
                .addValue("authorizedBy", a.authorizedBy(), Types.OTHER)
                .addValue("authorizedAt", a.authorizedAt(), Types.TIMESTAMP)
                .addValue("executedBy", a.executedBy(), Types.OTHER)
                .addValue("executedAt", a.executedAt(), Types.TIMESTAMP)
                .addValue("reference", a.reference(), Types.VARCHAR)
                .addValue("note", a.closingNote(), Types.VARCHAR)
                .addValue("cashDeliveredBy", a.cashDeliveredBy() == null ? null : a.cashDeliveredBy().name(),
                        Types.VARCHAR);
        if (a.id() == null) {
            GeneratedKeyHolder key = new GeneratedKeyHolder();
            jdbc.update("""
                    INSERT INTO loan_adjustments (loan_id, payment_id, type, amount, reason, status, requested_by,
                                                  requested_at)
                    VALUES (:loan, :payment, :type, :amount, :reason, :status, :requestedBy, :requestedAt)""",
                    values, key, new String[] {"id"});
            return findById(key.getKey().longValue()).orElseThrow();
        }
        // Lo solicitado (préstamo, pago, importe, motivo) nunca se reescribe: solo avanza el estado
        jdbc.update("""
                UPDATE loan_adjustments SET status = :status, authorized_by = :authorizedBy,
                       authorized_at = :authorizedAt, executed_by = :executedBy, executed_at = :executedAt,
                       reference = :reference, closing_note = :note, cash_delivered_by = :cashDeliveredBy
                 WHERE id = :id""", values.addValue("id", a.id()));
        return findById(a.id()).orElseThrow();
    }

    @Override
    public Optional<LoanAdjustment> findById(Long id) {
        return jdbc.query("SELECT * FROM loan_adjustments WHERE id = :id", Map.of("id", id), MAPPER)
                .stream().findFirst();
    }

    @Override
    public List<LoanAdjustment> findByLoanId(Long loanId) {
        return jdbc.query("SELECT * FROM loan_adjustments WHERE loan_id = :loan ORDER BY id DESC",
                Map.of("loan", loanId), MAPPER);
    }
}
