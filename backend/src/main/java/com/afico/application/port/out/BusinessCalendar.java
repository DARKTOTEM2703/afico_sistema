package com.afico.application.port.out;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Fecha de negocio financiera: vencimientos, mora, semáforo, ruta y pagos. En simulación puede adelantarse.
 *
 * Sesiones, tokens, límites de peticiones y registros de auditoría usan siempre el reloj real y NO deben
 * depender de esta interfaz.
 */
public interface BusinessCalendar {

    LocalDate today();

    /** La fecha de negocio con la hora real. */
    LocalDateTime now();

    /** Días que la fecha de negocio va por delante de la real. */
    default int offsetDays() {
        return 0;
    }

    /** Sin adelanto: la fecha del reloj. */
    static BusinessCalendar of(Clock clock) {
        return new BusinessCalendar() {
            @Override
            public LocalDate today() {
                return LocalDate.now(clock);
            }

            @Override
            public LocalDateTime now() {
                return LocalDateTime.now(clock);
            }
        };
    }
}
