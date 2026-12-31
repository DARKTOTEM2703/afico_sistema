package com.afico.domain.service;

import com.afico.domain.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Único lugar que reparte un préstamo en capital e interés por cuota.
 *
 * AMORTIZED (préstamos nuevos): cuota fija sobre saldos con tasa anual. Cada periodo cobra
 * tasa anual / periodos por año sobre el capital que aún se debe; el resto de la cuota abona a capital.
 * FLAT: cargo fijo sobre el capital por todo el plazo; la tasa NO es anual. Es como se crearon los
 * préstamos anteriores, que conservan sus importes.
 *
 * Periodos por año: diaria 312 (26 pagos al mes, sin domingos), semanal 52, quincenal 26, mensual 12.
 * El interés es por periodo, no por días naturales transcurridos.
 */
public final class Amortization {

    public enum Method { AMORTIZED, FLAT }

    public record Share(BigDecimal principal, BigDecimal interest) {
        public BigDecimal total() {
            return principal.add(interest);
        }
    }

    public static final int MAX_INSTALLMENTS = 365;

    private Amortization() {
    }

    public static int periodsPerYear(String frequency) {
        return switch (frequency) {
            case "DAILY" -> 312;
            case "WEEKLY" -> 52;
            case "BIWEEKLY" -> 26;
            case "MONTHLY" -> 12;
            default -> throw new IllegalArgumentException("Unknown frequency: " + frequency);
        };
    }

    /** La fecha un periodo de cobro después (sin ajustar domingos: eso lo hace el calendario de cuotas). */
    public static LocalDate periodAfter(LocalDate date, String frequency) {
        return switch (frequency) {
            case "DAILY" -> date.plusDays(1);
            case "WEEKLY" -> date.plusWeeks(1);
            case "BIWEEKLY" -> date.plusWeeks(2);
            case "MONTHLY" -> date.plusMonths(1);
            default -> throw new IllegalArgumentException("Unknown frequency: " + frequency);
        };
    }

    /** Cuotas que corresponden a un plazo en meses (semanal y quincenal se redondean al entero más cercano). */
    public static int installmentsFor(String frequency, int months) {
        return BigDecimal.valueOf((long) months * periodsPerYear(frequency))
                .divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP)
                .intValueExact();
    }

    public static List<Share> schedule(Method method, BigDecimal principal, BigDecimal rate, String frequency,
                                       int installments) {
        return method == Method.FLAT ? flat(principal, rate, installments)
                : amortized(principal, rate, frequency, installments);
    }

    /** Cuotas iguales redondeadas hacia abajo; la última absorbe los centavos para que la suma sea exacta. */
    private static List<Share> flat(BigDecimal principal, BigDecimal rate, int count) {
        BigDecimal interest = principal.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal total = principal.add(interest);
        BigDecimal n = BigDecimal.valueOf(count);
        BigDecimal amount = total.divide(n, 2, RoundingMode.DOWN);
        BigDecimal part = interest.divide(n, 2, RoundingMode.DOWN);
        BigDecimal allButLast = BigDecimal.valueOf(count - 1L);

        List<Share> shares = new ArrayList<>(count);
        for (int i = 1; i < count; i++) {
            shares.add(new Share(amount.subtract(part), part));
        }
        BigDecimal lastInterest = interest.subtract(part.multiply(allButLast));
        shares.add(new Share(total.subtract(amount.multiply(allButLast)).subtract(lastInterest), lastInterest));
        return shares;
    }

    private static List<Share> amortized(BigDecimal principal, BigDecimal rate, String frequency, int count) {
        MathContext mc = MathContext.DECIMAL128;
        BigDecimal periodRate = rate.divide(BigDecimal.valueOf(100L * periodsPerYear(frequency)), mc);
        BigDecimal raw;
        if (periodRate.signum() == 0) {
            raw = principal.divide(BigDecimal.valueOf(count), mc);
        } else {
            BigDecimal growth = BigDecimal.ONE.add(periodRate).pow(count, mc);
            raw = principal.multiply(periodRate, mc).multiply(growth, mc).divide(growth.subtract(BigDecimal.ONE), mc);
        }
        BigDecimal payment = raw.setScale(2, RoundingMode.HALF_UP);

        BigDecimal balance = principal.setScale(2, RoundingMode.HALF_UP);
        List<Share> shares = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            BigDecimal interest = balance.multiply(periodRate, mc).setScale(2, RoundingMode.HALF_UP);
            // La última cuota liquida el capital que quede, con sus centavos
            BigDecimal capital = i < count ? payment.subtract(interest) : balance;
            if (i < count && (capital.signum() < 0 || capital.compareTo(balance) >= 0)) {
                // Al redondear a centavos la deuda se acabaría antes de la última cuota
                throw new BusinessRuleException("Con ese capital, tasa y plazo no sale una cuota fija exacta en "
                        + "centavos (" + count + " cuotas). Reduzca el plazo.");
            }
            shares.add(new Share(capital, interest));
            balance = balance.subtract(capital);
        }
        return shares;
    }
}
