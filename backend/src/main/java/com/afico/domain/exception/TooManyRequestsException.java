package com.afico.domain.exception;

/** Se superó un límite de intentos o solicitudes (HTTP 429). */
public class TooManyRequestsException extends DomainException {
    public TooManyRequestsException(String message) { super(message); }
}
