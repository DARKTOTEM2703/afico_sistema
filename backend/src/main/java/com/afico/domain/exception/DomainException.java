package com.afico.domain.exception;

/** Base de errores de negocio: el mensaje es seguro para mostrarse al cliente. */
public abstract class DomainException extends RuntimeException {
    protected DomainException(String message) { super(message); }
}
