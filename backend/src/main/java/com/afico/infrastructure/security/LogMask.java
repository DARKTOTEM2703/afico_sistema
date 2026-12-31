package com.afico.infrastructure.security;

/** Deja los registros útiles sin escribir datos personales completos. */
public final class LogMask {

    private LogMask() {
    }

    /** jperez@dominio.com -> j***@dominio.com */
    public static String email(String email) {
        if (email == null) {
            return null;
        }
        int at = email.indexOf('@');
        return at < 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }
}
