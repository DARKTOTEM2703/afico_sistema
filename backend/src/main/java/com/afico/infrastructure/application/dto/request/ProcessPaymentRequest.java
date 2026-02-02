package com.afico.infrastructure.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request para procesar un pago directo con token de tarjeta
 * Usando Checkout API + API de Pagos de Mercado Pago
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
    
    @NotBlank(message = "El nombre del titular es obligatorio")
    private String cardholderName;
    
    @NotBlank(message = "El email del titular es obligatorio")
    private String cardholderEmail;
    
    private Integer installments; // Número de cuotas (1 por defecto)
}
