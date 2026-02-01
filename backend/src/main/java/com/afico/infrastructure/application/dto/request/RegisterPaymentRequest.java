package com.afico.infrastructure.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para registrar un pago presencial
 * Requiere QR del cliente para validar presencia física
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegisterPaymentRequest {
    
    @NotBlank(message = "El ID del préstamo es obligatorio")
    private String loanId;
    
    @NotNull(message = "El monto es obligatorio")
    private Double amount;
    
    @NotBlank(message = "El QR del cliente es obligatorio")
    private String clientQrCode;
    
    @NotNull(message = "La latitud es obligatoria")
    private Double latitude;
    
    @NotNull(message = "La longitud es obligatoria")
    private Double longitude;
    
    private String paymentMethod; // "EFECTIVO", "TRANSFERENCIA"
    
    private String notes;
    
    private String receiptImageUrl; // URL de la foto del comprobante (opcional)
}
