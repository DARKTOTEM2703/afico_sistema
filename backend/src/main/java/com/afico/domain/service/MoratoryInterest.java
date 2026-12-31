package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.MoratoryTimeline;
import com.afico.domain.model.Movement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Interés moratorio de una cuota: tasa del contrato vigente cada día sobre el CAPITAL vencido pendiente, por días
 * naturales.
 * El interés (ordinario o moratorio) nunca forma parte de la base.
 *
 * Es una función de la cuota y su historial: se puede recalcular cualquier fecha y siempre da lo mismo.
 * El día que vence no genera mora; el día en que se paga todavía se cobra sobre el capital anterior al pago.
 */
public final class MoratoryInterest {

    /** Días (ambos inclusive) con el mismo capital vencido y las mismas condiciones. */
    public record Segment(LocalDate from, LocalDate to, int days, BigDecimal principal, BigDecimal amount,
                          MoratoryTerms terms) {
    }

    /** @param total acumulado de la cuota ya redondeado según el contrato */
    public record Accrual(int installment, List<Segment> segments, BigDecimal total) {
    }

    private MoratoryInterest() {
    }

    public static Accrual accrued(AmortizationSchedule installment, List<Movement> history, MoratoryTimeline timeline,
                                  LocalDate asOf) {
        int number = installment.getInstallmentNumber();
        BigDecimal none = BigDecimal.ZERO.setScale(2);
        LocalDate first = installment.getDueDate().plusDays(1);
        if (installment.isBreakdownMissing() || first.isAfter(asOf)) {
            return new Accrual(number, List.of(), none);
        }

        List<Movement> capital = history.stream()
                .filter(m -> m.concept() == Movement.Concept.PRINCIPAL && m.installment() == number
                        && (m.kind() == Movement.Kind.APPLICATION || m.kind() == Movement.Kind.REVERSAL))
                .toList();
        BigDecimal coveredNow = installment.getPaidAmount().subtract(installment.getInterestAmount())
                .max(BigDecimal.ZERO);

        TreeSet<LocalDate> starts = new TreeSet<>();
        starts.add(first);
        for (Movement m : capital) {
            LocalDate next = m.date().plusDays(1); // el pago reduce la base a partir del día siguiente
            if (next.isAfter(first) && !next.isAfter(asOf)) {
                starts.add(next);
            }
        }
        for (LocalDate boundary : timeline.boundaries()) {
            if (boundary.isAfter(first) && !boundary.isAfter(asOf)) {
                starts.add(boundary);
            }
        }

        // Se redondea una sola vez mientras no cambie la regla de redondeo
        BigDecimal total = none;
        Map<BigDecimal, BigDecimal> numerators = new LinkedHashMap<>(); // por divisor
        MoratoryTerms.Rounding rounding = null;
        List<Segment> segments = new ArrayList<>();
        for (LocalDate start : starts) {
            MoratoryTerms terms = timeline.on(start);
            if (!terms.charges() || start.isBefore(terms.accrualStart())) {
                continue;
            }
            LocalDate following = starts.higher(start);
            LocalDate end = following == null ? asOf : following.minusDays(1);
            BigDecimal coveredThen = coveredNow.subtract(capital.stream()
                    .filter(m -> !m.date().isBefore(start))
                    .map(Movement::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            BigDecimal base = installment.getPrincipalAmount().subtract(coveredThen).max(BigDecimal.ZERO);
            if (base.signum() == 0) {
                continue;
            }
            if (rounding != null && rounding != terms.rounding()) {
                total = total.add(rounded(numerators, rounding));
                numerators.clear();
            }
            rounding = terms.rounding();
            int days = Math.toIntExact(ChronoUnit.DAYS.between(start, end) + 1);
            BigDecimal divisor = BigDecimal.valueOf(100L * (terms.dayBasis() == null ? 1 : terms.dayBasis()));
            BigDecimal part = base.multiply(terms.rate()).multiply(BigDecimal.valueOf(days));
            numerators.merge(divisor, part, BigDecimal::add);
            segments.add(new Segment(start, end, days, base, part.divide(divisor, 6, RoundingMode.HALF_EVEN), terms));
        }
        if (rounding != null) {
            total = total.add(rounded(numerators, rounding));
        }
        return new Accrual(number, segments, total);
    }

    private static BigDecimal rounded(Map<BigDecimal, BigDecimal> numerators, MoratoryTerms.Rounding rounding) {
        return numerators.entrySet().stream()
                .map(e -> e.getValue().divide(e.getKey(), 10, RoundingMode.HALF_EVEN))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, rounding.mode());
    }

    /** Con las mismas condiciones para todos los días. */
    public static Accrual accrued(AmortizationSchedule installment, List<Movement> history, MoratoryTerms terms,
                                  LocalDate asOf) {
        return accrued(installment, history, MoratoryTimeline.of(terms), asOf);
    }

    /** Mora ya cobrada de la cuota (neta de reversos). */
    public static BigDecimal paid(int installment, List<Movement> history) {
        return history.stream()
                .filter(m -> m.concept() == Movement.Concept.MORATORY && m.installment() == installment)
                .map(Movement::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Mora por cobrar de la cuota a la fecha. */
    public static BigDecimal due(AmortizationSchedule installment, List<Movement> history, MoratoryTimeline timeline,
                                 LocalDate asOf) {
        return accrued(installment, history, timeline, asOf).total()
                .subtract(paid(installment.getInstallmentNumber(), history))
                .max(BigDecimal.ZERO);
    }

    public static BigDecimal due(AmortizationSchedule installment, List<Movement> history, MoratoryTerms terms,
                                 LocalDate asOf) {
        return due(installment, history, MoratoryTimeline.of(terms), asOf);
    }
}
