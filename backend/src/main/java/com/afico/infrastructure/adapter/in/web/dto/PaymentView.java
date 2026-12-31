package com.afico.infrastructure.adapter.in.web.dto;

import com.afico.infrastructure.adapter.out.persistence.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentView(
        Long id,
        String paymentCode,
        BigDecimal amount,
        BigDecimal appliedAmount,
        String paymentMethod,
        LocalDateTime paymentDate,
        String clientName,
        String loanId,
        String loanCode,
        String collectorName,
        Boolean gpsValidated,
        Boolean qrValidated,
        BigDecimal distanceMeters,
        String status,
        /** Lo devuelto de este pago; si es total, igual al monto. */
        BigDecimal refundedAmount,
        /** Solo en los cobros de hoy: lo que se resta del efectivo por entregar del cobrador. */
        BigDecimal cashDeducted) {

    public static PaymentView of(Payment payment, BigDecimal refunded) {
        return new PaymentView(payment.getId(), payment.getPaymentCode(), payment.getAmount(),
                payment.getAppliedAmount(), payment.getPaymentMethod(), payment.getPaymentDate(),
                payment.getClient().getFullName(), String.valueOf(payment.getLoan().getId()),
                payment.getLoan().getLoanCode(),
                payment.getCollector() == null ? null : payment.getCollector().getFullName(),
                payment.getGpsValidated(), payment.getQrValidated(), payment.getDistanceMeters(), payment.getStatus(),
                "REFUNDED".equals(payment.getStatus()) ? payment.getAmount() : refunded, null);
    }

    public PaymentView withCashDeducted(BigDecimal deducted) {
        return new PaymentView(id, paymentCode, amount, appliedAmount, paymentMethod, paymentDate, clientName, loanId,
                loanCode, collectorName, gpsValidated, qrValidated, distanceMeters, status, refundedAmount, deducted);
    }
}
