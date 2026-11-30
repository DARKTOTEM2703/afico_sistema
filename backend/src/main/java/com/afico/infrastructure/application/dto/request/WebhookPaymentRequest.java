package com.afico.infrastructure.application.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload para webhook de Mercado Pago
 * 
 * Estructura simplificada del IPN de Mercado Pago
 * Incluye solo campos necesarios para procesar pagos
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WebhookPaymentRequest {

    /**
     * ID del pago en Mercado Pago
     */
    @JsonProperty("id")
    private String paymentId;

    /**
     * Estado del pago: approved, rejected, cancelled, etc.
     */
    @JsonProperty("status")
    private String status;

    /**
     * Monto de la transacción
     */
    @JsonProperty("transaction_amount")
    private Double amount;

    /**
     * Email del pagador
     */
    @JsonProperty("payer_email")
    private String payerEmail;

    /**
     * Referencia externa (ej: loanId)
     */
    @JsonProperty("external_reference")
    private String externalReference;

    /**
     * Tipo de evento: payment
     */
    @JsonProperty("type")
    private String type;

    /**
     * Action que desencadenó el webhook: payment.created, payment.updated
     */
    @JsonProperty("action")
    private String action;
}
