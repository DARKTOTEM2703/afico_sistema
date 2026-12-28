package com.afico.domain.exception;

/** La pasarela rechazó la solicitud o no respondió (HTTP 502). */
public class PaymentGatewayException extends DomainException {

    private final boolean outcomeKnown;

    /**
     * @param outcomeKnown true si consta que no se cobró; false si no se sabe (p. ej. se agotó el tiempo de espera)
     */
    public PaymentGatewayException(String message, boolean outcomeKnown, Throwable cause) {
        super(message);
        initCause(cause);
        this.outcomeKnown = outcomeKnown;
    }

    public boolean isOutcomeKnown() {
        return outcomeKnown;
    }
}
