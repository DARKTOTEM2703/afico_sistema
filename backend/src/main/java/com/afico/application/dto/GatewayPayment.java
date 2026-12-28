package com.afico.application.dto;

import java.math.BigDecimal;

/**
 * Estado de un pago según la pasarela, sin depender de su SDK.
 *
 * @param id             id del pago en la pasarela
 * @param loanId         préstamo al que corresponde (sale de la referencia externa)
 * @param refundedAmount monto reembolsado hasta ahora
 */
public record GatewayPayment(
        String id,
        Long loanId,
        Status status,
        String statusDetail,
        BigDecimal amount,
        BigDecimal refundedAmount) {

    public enum Status { APPROVED, PENDING, REJECTED, REFUNDED }
}
