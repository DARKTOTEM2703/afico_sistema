package com.afico.infrastructure.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request para procesar un pago directo con token de tarjeta
 * Usando Checkout API + API de Pagos de Mercado Pago
 * 
 * IMPORTANTE: idempotencyKey debe ser único por intento de pago
 * Permite reutilizar respuesta si el cliente reintenta
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessPaymentRequest {
    
    @NotNull(message = "El ID del préstamo es obligatorio")
    private Long loanId;
    
    @NotNull(message = "El monto es obligatorio")
    @Positive(message = "El monto debe ser positivo")
    private BigDecimal amount;
    
    @NotBlank(message = "La descripción es obligatoria")
    private String description;
    
    @NotBlank(message = "El token de la tarjeta es obligatorio")
    private String cardToken;
    
    /** Marca de la tarjeta según Mercado Pago (visa, master, amex...); la entrega su SDK del navegador. */
    @NotBlank(message = "El medio de pago es obligatorio")
    private String paymentMethodId;

    @NotBlank(message = "El nombre del titular es obligatorio")
    private String cardholderName;
    
    @NotBlank(message = "El email del titular es obligatorio")
    private String cardholderEmail;
    
    /**
     * Clave de idempotencia: UUID único por intento de pago
     * Protege contra duplicados si el cliente reintenta
     * El cliente debe generar esto y reutilizar en reintentos
     */
    @NotBlank(message = "La clave de idempotencia es obligatoria")
    @jakarta.validation.constraints.Size(max = 36, message = "La clave de idempotencia debe ser un UUID")
    private String idempotencyKey;
    
    private Integer installments; // Número de cuotas (1 por defecto)
}
