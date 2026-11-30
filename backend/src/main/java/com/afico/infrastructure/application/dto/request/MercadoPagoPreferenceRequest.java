package com.afico.infrastructure.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request para crear una preferencia de pago en Mercado Pago
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MercadoPagoPreferenceRequest {
    
    @NotNull(message = "El ID del préstamo es obligatorio")
    private Long loanId;
    
    @NotNull(message = "El monto es obligatorio")
    @Positive(message = "El monto debe ser positivo")
    private BigDecimal amount;
    
    @NotBlank(message = "La descripción es obligatoria")
    private String description;
    
    @NotBlank(message = "El email del pagador es obligatorio")
    private String payerEmail;
    
    private String payerName;
    
    private String payerPhone;
    
    // URLs de retorno
    private String successUrl;
    private String failureUrl;
    private String pendingUrl;
}
