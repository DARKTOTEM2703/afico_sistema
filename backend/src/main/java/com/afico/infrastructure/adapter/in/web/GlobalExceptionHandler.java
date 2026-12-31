package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Traduce excepciones a respuestas RFC 9457 (Problem Details).
 * Incluye además "success", "message" y "error" por compatibilidad con las apps actuales.
 * Los errores inesperados nunca exponen detalle interno: se devuelve un código de
 * correlación y el detalle queda solo en el log.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private ResponseEntity<Object> problem(HttpStatusCode status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        pd.setProperty("success", false);
        pd.setProperty("message", detail);
        pd.setProperty("error", detail);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(pd);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<Object> notFound(ResourceNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Recurso no encontrado", e.getMessage());
    }

    @ExceptionHandler(InvalidTokenException.class)
    ResponseEntity<Object> invalidToken(InvalidTokenException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Token inválido", e.getMessage());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    ResponseEntity<Object> tooMany(TooManyRequestsException e) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas solicitudes", e.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<Object> conflict(ConflictException e) {
        return problem(HttpStatus.CONFLICT, "Conflicto", e.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<Object> businessRule(BusinessRuleException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Regla de negocio", e.getMessage());
    }

    @ExceptionHandler(PaymentGatewayException.class)
    ResponseEntity<Object> gateway(PaymentGatewayException e) {
        String detail = e.isOutcomeKnown()
                ? "El pago no pudo procesarse. No se realizó ningún cargo."
                : "No pudimos confirmar el pago. No lo repita: verifique el historial en unos minutos.";
        return problem(HttpStatus.BAD_GATEWAY, "Pasarela de pagos", detail);
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    ResponseEntity<Object> unavailable(ServiceUnavailableException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Servicio no disponible", e.getMessage());
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    ResponseEntity<Object> forbidden(ForbiddenOperationException e) {
        return problem(HttpStatus.FORBIDDEN, "Acceso denegado", e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> denied(AccessDeniedException e) {
        return problem(HttpStatus.FORBIDDEN, "Acceso denegado", "No tiene permisos para esta operación");
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> unauthenticated(AuthenticationException e) {
        return problem(HttpStatus.UNAUTHORIZED, "No autenticado", "Credenciales inválidas o sesión vencida");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> integrity(DataIntegrityViolationException e) {
        log.warn("Violación de integridad: {}", e.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "Conflicto", "La operación entra en conflicto con datos existentes");
    }

    /** Cuerpo que no es multipart, o multipart mal formado. */
    @ExceptionHandler(MultipartException.class)
    ResponseEntity<Object> multipart(MultipartException e) {
        return problem(HttpStatus.BAD_REQUEST, "Solicitud inválida", "Envíe el archivo como multipart/form-data");
    }

    /** Las IllegalArgumentException del dominio actual traen mensajes propios (validaciones). */
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Object> illegalArgument(IllegalArgumentException e) {
        return problem(HttpStatus.BAD_REQUEST, "Solicitud inválida", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception e) {
        String ref = UUID.randomUUID().toString().substring(0, 8);
        log.error("Error inesperado [ref={}]", ref, e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error inesperado. Referencia: " + ref);
    }

    /** Bean Validation (@Valid): 400 con el detalle por campo. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos inválidos");
        pd.setTitle("Validación");
        pd.setProperty("success", false);
        pd.setProperty("message", "Datos inválidos");
        pd.setProperty("error", "Datos inválidos");
        pd.setProperty("fields", fields);
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_PROBLEM_JSON).body(pd);
    }
}
