package com.afico.domain.exception;

/** El recurso solicitado no existe (HTTP 404). */
public class ResourceNotFoundException extends DomainException {
    public ResourceNotFoundException(String message) { super(message); }
}
