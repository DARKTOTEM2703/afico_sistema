package com.afico.domain.exception;

/** Conflicto con el estado actual, p. ej. duplicado (HTTP 409). */
public class ConflictException extends DomainException {
    public ConflictException(String message) { super(message); }
}
