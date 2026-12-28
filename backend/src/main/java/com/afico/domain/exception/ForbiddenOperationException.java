package com.afico.domain.exception;

/** El usuario está autenticado, pero la operación no le corresponde (p. ej. cobrar un préstamo de otro cobrador). */
public class ForbiddenOperationException extends DomainException {
    public ForbiddenOperationException(String message) { super(message); }
}
