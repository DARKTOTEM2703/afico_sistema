package com.afico.application.port.out;

import java.util.List;

/** Puerto de salida hacia el modelo de lenguaje que redacta el resumen de la cartera. */
public interface PortfolioNarratorPort {

    boolean isConfigured();

    /** @param figures indicadores agregados ya calculados y formateados, sin datos personales */
    Narrative describe(String figures);

    record Narrative(String headline, List<String> findings, List<String> actions) {
    }
}
