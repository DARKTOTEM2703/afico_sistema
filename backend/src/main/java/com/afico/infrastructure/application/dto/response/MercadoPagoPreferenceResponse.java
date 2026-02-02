package com.afico.infrastructure.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response con la preferencia de Mercado Pago creada
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MercadoPagoPreferenceResponse {
    
    private boolean success;
    private String message;
    private String preferenceId;
    private String initPoint; // URL para redireccionar al usuario
    private String sandboxInitPoint; // URL para sandbox
    
    public MercadoPagoPreferenceResponse(boolean success, String message) {
        this.success = success;
        this.message = message;
    }
}
