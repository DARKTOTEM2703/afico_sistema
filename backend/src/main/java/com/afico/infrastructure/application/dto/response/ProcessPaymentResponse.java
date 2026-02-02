package com.afico.infrastructure.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response para procesos de pago directo con token
 * Contiene el resultado del procesamiento del pago en Mercado Pago
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessPaymentResponse {
    
    private boolean success;
    private String message;
    private String paymentId;      // ID del pago en Mercado Pago
    private String status;         // approved, pending, rejected
    private String error;          // Detalle del error si ocurre
    
    public ProcessPaymentResponse(boolean success, String message) {
        this.success = success;
        this.message = message;
    }
}
