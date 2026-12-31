package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.Movement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Interés moratorio de una cuota: tasa del contrato sobre el CAPITAL vencido pendiente, por días naturales.
 * El interés (ordinario o moratorio) nunca forma parte de la base.
 *
 * Es una función de la cuota y su historial: se puede recalcular cualquier fecha y siempre da lo mismo.
 * El día que vence no genera mora; el día en que se paga todavía se cobra sobre el capital anterior al pago.
 */
public final class MoratoryInterest {

    /** Días (ambos inclusive) con el mismo capital vencido. */
    public record Segment(LocalDate from, LocalDate to, int days, BigDecimal principal, BigDecimal amount) {
    }

    /** @param total acumulado de la cuota ya redondeado según el contrato */
    public record Accrual(int installment, List<Segment> segments, BigDecimal total) {
    }

    private MoratoryInterest() {
    }

    public static Accrual accrued(AmortizationSchedule installment, List<Movement> history, MoratoryTerms terms,
                                  LocalDate asOf) {
        int number = installment.getInstallmentNumber();
        BigDecimal none = BigDecimal.ZERO.setScale(2);
        if (!terms.charges() || installment.isBreakdownMissing()) {
            return new Accrual(number, List.of(), none);
        }
        LocalDate first = installment.getDueDate().plusDays(1);
        if (terms.accrualStart().isAfter(first)) {
            first = terms.accrualStart();
        }
        if (first.isAfter(asOf)) {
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

        BigDecimal divisor = BigDecimal.valueOf(100L * (terms.dayBasis() == null ? 1 : terms.dayBasis()));
        BigDecimal numerator = BigDecimal.ZERO;
        List<Segment> segments = new ArrayList<>();
        for (LocalDate start : starts) {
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
            int days = Math.toIntExact(ChronoUnit.DAYS.between(start, end) + 1);
            BigDecimal part = base.multiply(terms.rate()).multiply(BigDecimal.valueOf(days));
            numerator = numerator.add(part);
            segments.add(new Segment(start, end, days, base, part.divide(divisor, 6, RoundingMode.HALF_EVEN)));
        }
        BigDecimal total = numerator.divide(divisor, 10, RoundingMode.HALF_EVEN)
                .setScale(2, terms.rounding().mode());
        return new Accrual(number, segments, total);
    }

    /** Mora ya cobrada de la cuota (neta de reversos). */
    public static BigDecimal paid(int installment, List<Movement> history) {
        return history.stream()
                .filter(m -> m.concept() == Movement.Concept.MORATORY && m.installment() == installment)
                .map(Movement::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Mora por cobrar de la cuota a la fecha. */
    public static BigDecimal due(AmortizationSchedule installment, List<Movement> history, MoratoryTerms terms,
                                 LocalDate asOf) {
        return accrued(installment, history, terms, asOf).total()
                .subtract(paid(installment.getInstallmentNumber(), history))
                .max(BigDecimal.ZERO);
    }
}
