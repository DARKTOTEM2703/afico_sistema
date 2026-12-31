package com.afico.domain.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * RN-02: semáforo de mora. Única definición de "atrasado" en todo el sistema. Es informativo: no aplica
 * cargos ni sanciones.
 *
 * La mora vigente siempre se deriva de la fecha de pago, no de un valor guardado:
 * así es correcta aunque el servidor haya estado apagado (Cloud Run escala a cero).
 */
public final class DelinquencyPolicy {

    public static final String ON_TIME = "AL_CORRIENTE";
    public static final String LATE = "ATRASADO";
    public static final String VERY_LATE = "MUY_ATRASADO";
    public static final String PROLONGED = "PROLONGADO";

    /** Estados de un préstamo que todavía debe cobrarse. */
    public static final List<String> COLLECTABLE = List.of("ACTIVE", "OVERDUE", "DEFAULTED");

    /**
     * @param recentMaxDays   hasta aquí es "Atraso reciente"
     * @param followUpMaxDays hasta aquí es "Requiere seguimiento"; después, "Morosidad prolongada"
     */
    public record Ranges(int recentMaxDays, int followUpMaxDays) {
        public static final Ranges DEFAULT = new Ranges(7, 30);
    }

    private DelinquencyPolicy() {
    }

    /** Una cuota que vence hoy todavía no está vencida. */
    public static int daysOverdue(LocalDate dueDate, LocalDate today) {
        if (dueDate == null || !dueDate.isBefore(today)) {
            return 0;
        }
        return Math.toIntExact(ChronoUnit.DAYS.between(dueDate, today));
    }

    /**
     * Días de atraso de un préstamo. Se cuentan desde la primera cuota sin cubrir; un préstamo sin calendario
     * que no la tiene cuenta desde su vencimiento final.
     */
    public static int daysOverdue(String status, LocalDate nextPaymentDate, LocalDate dueDate, BigDecimal balance,
                                  LocalDate today) {
        if (!COLLECTABLE.contains(status)) {
            return 0;
        }
        if (nextPaymentDate != null) {
            return daysOverdue(nextPaymentDate, today);
        }
        return balance.signum() > 0 ? daysOverdue(dueDate, today) : 0;
    }

    /** Un préstamo marcado como vencido sin fecha para contar días requiere seguimiento: no se inventan días. */
    public static String levelFor(String status, int daysOverdue, Ranges ranges) {
        if (daysOverdue == 0 && ("OVERDUE".equals(status) || "DEFAULTED".equals(status))) {
            return VERY_LATE;
        }
        return statusFor(daysOverdue, ranges);
    }

    public static String statusFor(int daysOverdue, Ranges ranges) {
        if (daysOverdue <= 0) {
            return ON_TIME;
        }
        if (daysOverdue <= ranges.recentMaxDays()) {
            return LATE;
        }
        return daysOverdue <= ranges.followUpMaxDays() ? VERY_LATE : PROLONGED;
    }
}
