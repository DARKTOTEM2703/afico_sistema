package com.afico.domain.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * RN-02: semáforo de mora. Única definición de "atrasado" en todo el sistema.
 *
 * La mora vigente siempre se deriva de la próxima fecha de pago, no de un valor guardado:
 * así es correcta aunque el servidor haya estado apagado (Cloud Run escala a cero).
 */
public final class DelinquencyPolicy {

    /** Hasta este número de días el préstamo está ATRASADO; después, MUY_ATRASADO. */
    public static final int GRACE_DAYS = 7;

    public static final String ON_TIME = "AL_CORRIENTE";
    public static final String LATE = "ATRASADO";
    public static final String VERY_LATE = "MUY_ATRASADO";

    private DelinquencyPolicy() {
    }

    /** Una cuota que vence hoy todavía no está vencida. */
    public static int daysOverdue(LocalDate nextPaymentDate, LocalDate today) {
        if (nextPaymentDate == null || !nextPaymentDate.isBefore(today)) {
            return 0;
        }
        return Math.toIntExact(ChronoUnit.DAYS.between(nextPaymentDate, today));
    }

    public static String statusFor(int daysOverdue) {
        if (daysOverdue <= 0) {
            return ON_TIME;
        }
        return daysOverdue <= GRACE_DAYS ? LATE : VERY_LATE;
    }
}
