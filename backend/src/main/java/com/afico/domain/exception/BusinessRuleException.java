package com.afico.domain.exception;

/** Se viola una regla de negocio (HTTP 422). */
public class BusinessRuleException extends DomainException {
    public BusinessRuleException(String message) { super(message); }
}
