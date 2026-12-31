package com.afico.infrastructure.service;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Types;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Indicadores de la cartera SIMULADA. Cada uno dice cómo se calcula y de qué renglones sale.
 * No existen importes reales: la base no admite registros que no sean simulados.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SimulationDashboardService {

    /** SIMULADO: registrado en simulación. PROYECTADO: aún no ocurre. ESTIMACION: depende de un supuesto. */
    public enum Nature { SIMULADO, PROYECTADO, ESTIMACION }

    public record Line(String reference, String detail, LocalDate date, BigDecimal amount) {
    }

    public record Indicator(String key, String label, Nature nature, String formula, BigDecimal total,
                            List<Line> lines) {
    }

    public record RealOperations(boolean enabled, String note) {
    }

    public record Board(String mode, LocalDate from, LocalDate to, LocalDate asOf, List<Indicator> indicators,
                        List<String> notes, RealOperations real) {
    }

    /** Supuesto: el gasto mensual se prorratea sobre meses de 30 días. */
    private static final BigDecimal DAYS_PER_MONTH = BigDecimal.valueOf(30);
    private static final String OPEN = "l.status IN ('ACTIVE', 'OVERDUE', 'DEFAULTED')";

    private final NamedParameterJdbcTemplate jdbc;
    private final LoanRepository loans;
    private final LoanFinanceService finance;
    private final BusinessCalendar calendar;

    public Board board(LocalDate from, LocalDate to, UUID collectorId) {
        LocalDate today = calendar.today();
        LocalDate start = from != null ? from : today.withDayOfMonth(1);
        LocalDate end = to != null ? to : today;
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("El periodo termina antes de empezar");
        }
        var params = new MapSqlParameterSource()
                .addValue("from", start).addValue("to", end).addValue("today", today)
                .addValue("collector", collectorId, Types.OTHER);

        List<Indicator> board = new ArrayList<>();
        board.add(query("capitalPrestado", "Capital prestado simulado", Nature.SIMULADO,
                "Capital de los préstamos otorgados en el periodo (sin contar refinanciamientos)", """
                SELECT l.loan_code, 'Préstamo otorgado', COALESCE(l.granted_on, l.created_at::date), l.amount FROM loans l
                 WHERE COALESCE(l.granted_on, l.created_at::date) BETWEEN :from AND :to AND l.previous_loan_id IS NULL
                   AND l.status <> 'CANCELLED'""", params));
        board.add(query("capitalPendiente", "Capital pendiente", Nature.SIMULADO,
                "Capital sin cubrir hoy. Sin calendario de cuotas se muestra el saldo, que incluye interés", """
                SELECT l.loan_code, 'Capital sin cubrir', :today,
                       SUM(s.principal_amount - GREATEST(COALESCE(s.paid_amount, 0) - (s.interest_amount - s.interest_not_charged), 0))
                  FROM loans l JOIN payment_schedules s ON s.loan_id = l.id
                 WHERE %1$s GROUP BY l.id, l.loan_code
                HAVING SUM(s.principal_amount - GREATEST(COALESCE(s.paid_amount, 0) - (s.interest_amount - s.interest_not_charged), 0)) > 0
                UNION ALL
                SELECT l.loan_code, 'Sin calendario: saldo completo', :today, l.balance FROM loans l
                 WHERE %1$s AND l.balance > 0
                   AND NOT EXISTS (SELECT 1 FROM payment_schedules s WHERE s.loan_id = l.id)""".formatted(OPEN),
                params));
        board.add(query("capitalRecuperado", "Capital recuperado", Nature.SIMULADO,
                "Capital cubierto por pagos en el periodo, menos reversos. Para comparar con el capital prestado. "
                        + "No incluye préstamos sin calendario", """
                SELECT l.loan_code, 'Capital', m.effective_date, m.amount
                  FROM loan_movements m JOIN loans l ON l.id = m.loan_id
                 WHERE m.kind IN ('APPLICATION', 'REVERSAL') AND m.concept = 'PRINCIPAL'
                   AND m.effective_date BETWEEN :from AND :to""", params));
        board.add(query("interesesProyectados", "Intereses proyectados", Nature.PROYECTADO,
                "Interés ordinario aún no cubierto de las cuotas que vencen en el periodo, de hoy en adelante. "
                        + "Para proyectar más, elija una fecha Hasta futura", """
                SELECT l.loan_code, 'Cuota ' || s.payment_number, s.due_date,
                       (s.interest_amount - s.interest_not_charged) - LEAST(COALESCE(s.paid_amount, 0), s.interest_amount - s.interest_not_charged)
                  FROM loans l JOIN payment_schedules s ON s.loan_id = l.id
                 WHERE %s AND s.due_date BETWEEN GREATEST(CAST(:from AS date), CAST(:today AS date)) AND :to
                   AND s.interest_amount - s.interest_not_charged > COALESCE(s.paid_amount, 0)""".formatted(OPEN), params));
        board.add(query("interesesCalculados", "Intereses calculados", Nature.SIMULADO,
                "Interés ordinario de las cuotas que vencieron en el periodo, se hayan cobrado o no. De un préstamo "
                        + "refinanciado solo cuentan las vencidas hasta el refinanciamiento", """
                SELECT l.loan_code, 'Cuota ' || s.payment_number, s.due_date,
                       s.interest_amount - s.interest_not_charged
                  FROM loans l JOIN payment_schedules s ON s.loan_id = l.id
                 WHERE l.status <> 'CANCELLED' AND s.interest_amount > s.interest_not_charged
                   AND s.due_date BETWEEN :from AND LEAST(CAST(:to AS date), CAST(:today AS date))
                   AND NOT EXISTS (SELECT 1 FROM loans n
                                    WHERE n.previous_loan_id = l.id AND s.due_date > n.rollover_date)""", params));
        Indicator collected = query("interesesCobrados", "Intereses cobrados (simulados)", Nature.SIMULADO,
                "Interés ordinario y moratorio aplicado en el periodo, menos reversos", """
                SELECT l.loan_code, CASE m.concept WHEN 'MORATORY' THEN 'Moratorio' ELSE 'Ordinario' END,
                       m.effective_date, m.amount
                  FROM loan_movements m JOIN loans l ON l.id = m.loan_id
                 WHERE m.kind IN ('APPLICATION', 'REVERSAL') AND m.concept IN ('INTEREST', 'MORATORY')
                   AND m.effective_date BETWEEN :from AND :to""", params);
        board.add(collected);
        board.add(moratoryDue(collectorId, today));
        board.add(query("pagosSimulados", "Pagos simulados", Nature.SIMULADO,
                "Pagos confirmados con fecha dentro del periodo, incluidos los devueltos después "
                        + "(la devolución se muestra aparte)", """
                SELECT l.loan_code, p.payment_code, p.payment_date::date, p.amount
                  FROM payments p JOIN loans l ON l.id = p.loan_id
                 WHERE p.status IN ('COMPLETED', 'REFUNDED') AND p.payment_date::date BETWEEN :from AND :to""", params));
        board.add(query("carteraVencida", "Cartera vencida", Nature.SIMULADO,
                "Lo pendiente de las cuotas cuyo vencimiento ya pasó, al día de hoy (sin mora)", """
                SELECT l.loan_code, 'Cuota ' || s.payment_number || ' · ' || (CAST(:today AS date) - s.due_date)
                       || ' días de atraso', s.due_date, s.expected_amount - s.interest_not_charged - COALESCE(s.paid_amount, 0)
                  FROM loans l JOIN payment_schedules s ON s.loan_id = l.id
                 WHERE %s AND s.due_date < :today AND s.expected_amount - s.interest_not_charged > COALESCE(s.paid_amount, 0)"""
                .formatted(OPEN), params));
        board.add(query("pagosAdelantados", "Pagos adelantados", Nature.SIMULADO,
                "Saldo a favor de clientes que todavía no se aplica a una cuota", """
                SELECT l.loan_code, 'Saldo a favor', :today, l.advance_amount FROM loans l
                 WHERE l.advance_amount > 0""", params));
        board.add(query("reembolsosSimulados", "Reembolsos simulados", Nature.SIMULADO,
                "Dinero registrado como devuelto en el periodo", movementLines("REFUND", "Devolución", "-m.amount"),
                params));
        board.add(query("condonaciones", "Condonaciones simuladas", Nature.SIMULADO,
                "Interés moratorio perdonado con autorización en el periodo",
                movementLines("WAIVER", "Mora condonada", "m.amount"), params));

        List<String> notes = new ArrayList<>();
        if (collectorId == null) {
            Indicator business = expenses("gastosNegocio", "Gastos operativos estimados", "NEGOCIO", start, end);
            board.add(business);
            board.add(expenses("gastosTecnicos", "Costos técnicos estimados del software", "TECNICO", start, end));
            board.add(new Indicator("rentabilidadEstimada", "Rentabilidad estimada", Nature.ESTIMACION,
                    "Intereses cobrados (simulados) menos gastos operativos estimados. No incluye costos técnicos, "
                            + "pérdidas de capital, costo del dinero ni impuestos",
                    collected.total().subtract(business.total()), List.of(
                    new Line("Intereses cobrados", "Simulado", null, collected.total()),
                    new Line("Gastos operativos", "Estimación", null, business.total().negate()))));
        } else {
            notes.add("Los gastos y la rentabilidad no se reparten por cobrador: quite el filtro para verlos");
        }
        return new Board("SIMULATION", start, end, today, board, notes,
                new RealOperations(false, "Operaciones reales bloqueadas: no existen importes reales"));
    }

    private static String movementLines(String kind, String detail, String amount) {
        return "SELECT l.loan_code, '" + detail + "', m.effective_date, " + amount
                + " FROM loan_movements m JOIN loans l ON l.id = m.loan_id WHERE m.kind = '" + kind
                + "' AND m.effective_date BETWEEN :from AND :to";
    }

    private Indicator query(String key, String label, Nature nature, String formula, String sql,
                            MapSqlParameterSource params) {
        // Cada consulta usa el alias l para loans: el filtro por cobrador se aplica igual a todas
        String filtered = "SELECT * FROM (" + sql.replaceAll("FROM loans l\\b", "FROM " + scoped() + " l")
                .replaceAll("JOIN loans l\\b", "JOIN " + scoped() + " l") + ") AS r(reference, detail, day, amount) "
                + "ORDER BY day, reference";
        return indicator(key, label, nature, formula, jdbc.query(filtered, params, (rs, row) -> new Line(
                rs.getString("reference"), rs.getString("detail"), rs.getObject("day", LocalDate.class),
                rs.getBigDecimal("amount"))));
    }

    private static String scoped() {
        return "(SELECT * FROM loans WHERE CAST(:collector AS uuid) IS NULL OR collector_id = :collector)";
    }

    private Indicator moratoryDue(UUID collectorId, LocalDate today) {
        List<Loan> open = loans.findAll().stream()
                .filter(l -> collectorId == null
                        || l.getCollector() != null && collectorId.equals(l.getCollector().getId()))
                .toList();
        var summaries = finance.summaries(open);
        List<Line> lines = open.stream()
                .filter(l -> summaries.get(l.getId()).moratoryDue().signum() > 0)
                .map(l -> new Line(l.getLoanCode(), "Mora por cobrar", today, summaries.get(l.getId()).moratoryDue()))
                .toList();
        return indicator("moraPorCobrar", "Interés moratorio por cobrar", Nature.SIMULADO,
                "Mora calculada hoy, solo de préstamos con las condiciones del contrato completas", lines);
    }

    private Indicator expenses(String key, String label, String category, LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        List<Line> lines = jdbc.query("""
                SELECT name, monthly_amount FROM estimated_expenses
                 WHERE category = :category AND removed_at IS NULL ORDER BY name""",
                Map.of("category", category), (rs, row) -> {
                    BigDecimal monthly = rs.getBigDecimal("monthly_amount");
                    return new Line(rs.getString("name"), "$" + monthly + " al mes, " + days + " días", null,
                            monthly.multiply(BigDecimal.valueOf(days))
                                    .divide(DAYS_PER_MONTH, 2, RoundingMode.HALF_UP));
                });
        return indicator(key, label, Nature.ESTIMACION,
                "Supuesto: gasto mensual capturado, prorrateado por los días del periodo sobre 30", lines);
    }

    private static Indicator indicator(String key, String label, Nature nature, String formula, List<Line> lines) {
        return new Indicator(key, label, nature, formula,
                lines.stream().map(Line::amount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add), lines);
    }
}
