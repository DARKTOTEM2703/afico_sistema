package com.afico.domain.service;

import java.util.ArrayList;
import java.util.List;

/**
 * A quién cobrar primero, con motivos legibles. Es una regla fija y auditable, no un modelo:
 * la misma situación siempre da la misma prioridad.
 *
 * Supuesto: los pesos (atraso 50, cuotas acumuladas 30, tiempo sin pagar 20) son un criterio
 * operativo inicial; no provienen de un estudio y el negocio puede ajustarlos aquí.
 */
public final class CollectionPriority {

    private static final int DELAY_WEIGHT = 50;
    private static final int INSTALLMENTS_WEIGHT = 30;
    private static final int SILENCE_WEIGHT = 20;
    private static final int MAX_DAYS = 30;
    private static final int MAX_INSTALLMENTS = 5;
    /** Con cuántos días de anticipación se avisa que un préstamo va a pasar a "Requiere seguimiento". */
    private static final int WARNING_DAYS = 3;

    private CollectionPriority() {
    }

    public static Priority of(int daysOverdue, long installmentsDue, Integer daysSinceLastPayment) {
        return of(daysOverdue, installmentsDue, daysSinceLastPayment, DelinquencyPolicy.Ranges.DEFAULT);
    }

    /** @param daysSinceLastPayment null si nunca ha pagado */
    public static Priority of(int daysOverdue, long installmentsDue, Integer daysSinceLastPayment,
                              DelinquencyPolicy.Ranges ranges) {
        if (daysOverdue <= 0) {
            return new Priority(0, List.of("Vence hoy"));
        }
        List<String> reasons = new ArrayList<>();
        reasons.add(count(daysOverdue, "día de atraso", "días de atraso"));
        int daysToVeryLate = ranges.recentMaxDays() + 1 - daysOverdue;
        if (daysToVeryLate == 1) {
            reasons.add("Mañana pasa a requerir seguimiento");
        } else if (daysToVeryLate > 1 && daysToVeryLate <= WARNING_DAYS) {
            reasons.add("En " + daysToVeryLate + " días pasa a requerir seguimiento");
        }
        if (installmentsDue > 1) {
            reasons.add(installmentsDue + " cuotas por cobrar");
        }
        if (daysSinceLastPayment == null) {
            reasons.add("No ha hecho ningún pago");
        } else if (daysSinceLastPayment > ranges.recentMaxDays()) {
            reasons.add(daysSinceLastPayment + " días sin pagar");
        }
        double score = share(daysOverdue, MAX_DAYS) * DELAY_WEIGHT
                + share(installmentsDue, MAX_INSTALLMENTS) * INSTALLMENTS_WEIGHT
                + share(daysSinceLastPayment == null ? MAX_DAYS : daysSinceLastPayment, MAX_DAYS) * SILENCE_WEIGHT;
        return new Priority((int) Math.round(score), List.copyOf(reasons));
    }

    private static double share(long value, int max) {
        return (double) Math.max(0, Math.min(value, max)) / max;
    }

    private static String count(long n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    /** @param score de 0 (vence hoy) a 100 */
    public record Priority(int score, List<String> reasons) {
    }
}
