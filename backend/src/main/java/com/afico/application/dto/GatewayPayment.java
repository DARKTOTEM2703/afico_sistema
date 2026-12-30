package com.afico.application.dto;

import java.math.BigDecimal;

/**
 * Estado de un pago según la pasarela, sin depender de su SDK.
 *
 * @param id             id del pago en la pasarela
 * @param loanId         préstamo al que corresponde (sale de la referencia externa)
 * @param refundedAmount monto reembolsado hasta ahora
 * @param idempotencyKey clave del cobro con tarjeta que lo originó; null si no viene de uno
 */
public record GatewayPayment(
        String id,
        Long loanId,
        Status status,
        String statusDetail,
        BigDecimal amount,
        BigDecimal refundedAmount,
        String idempotencyKey) {

    public enum Status { APPROVED, PENDING, REJECTED, REFUNDED }

    public GatewayPayment(String id, Long loanId, Status status, String statusDetail, BigDecimal amount,
                          BigDecimal refundedAmount) {
        this(id, loanId, status, statusDetail, amount, refundedAmount, null);
    }
}
