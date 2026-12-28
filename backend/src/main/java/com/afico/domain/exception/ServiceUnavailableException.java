package com.afico.domain.exception;

/** Un servicio externo no crítico no respondió como se esperaba (HTTP 503). */
public class ServiceUnavailableException extends DomainException {

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message);
        initCause(cause);
    }
}
