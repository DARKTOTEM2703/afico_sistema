package com.afico.domain.model;

/**
 * El sistema solo opera en simulación: datos ficticios y pasarela de pruebas.
 *
 * No hay variable de entorno, ajuste, ruta ni rol que habilite dinero real, a propósito. Hacerlo exige
 * cambiar código y la base de datos (ver V18), con la autorización del dueño y la preparación jurídica,
 * fiscal, contractual, técnica y operativa.
 */
public final class FinancialMode {

    public static final String CURRENT = "SIMULATION";

    private static final String TEST_PREFIX = "TEST-";

    private FinancialMode() {
    }

    /** Solo las credenciales de prueba pueden hablar con la pasarela. */
    public static boolean isTestCredential(String credential) {
        return credential != null && credential.startsWith(TEST_PREFIX);
    }
}
