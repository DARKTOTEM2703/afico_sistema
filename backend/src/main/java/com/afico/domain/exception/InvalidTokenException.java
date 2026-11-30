package com.afico.domain.exception;

/** Token inválido, vencido o no reconocido (HTTP 401). */
public class InvalidTokenException extends DomainException {
    public InvalidTokenException(String message) { super(message); }
}
