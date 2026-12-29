package com.afico.application.port.out;

import java.time.LocalDate;
import java.util.Optional;

/** Estado del resumen con IA, común a todas las instancias: turno para generar, cuota diaria y último resultado. */
public interface SummaryStorePort {

    /** @return false si otra petición ya está generando el resumen */
    boolean tryStart();

    void finish();

    /** Aparta un resumen de la cuota del día. @return false si ya se agotó */
    boolean consumeQuota(LocalDate day, int dailyLimit);

    /** @return el resumen guardado, solo si se redactó con exactamente estas cifras */
    Optional<String> findFor(String figures);

    void save(String figures, String summary);
}
