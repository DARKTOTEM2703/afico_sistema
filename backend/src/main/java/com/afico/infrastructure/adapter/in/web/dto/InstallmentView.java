package com.afico.infrastructure.adapter.in.web.dto;

import com.afico.infrastructure.adapter.out.persistence.entity.PaymentSchedule;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InstallmentView(int number, LocalDate dueDate, BigDecimal principal, BigDecimal interest,
                              BigDecimal expectedAmount, BigDecimal paidAmount, LocalDate paymentDate, String status,
                              BigDecimal moratoryDue, BigDecimal interestNotCharged) {

    public static InstallmentView of(PaymentSchedule s, LocalDate today, BigDecimal moratoryDue) {
        // Una cuota cubierta que todavía debe mora no está pagada
        String status = "PAID".equals(s.getStatus()) && moratoryDue.signum() > 0 ? "PARTIAL" : s.getStatus();
        boolean overdue = !"PAID".equals(status) && s.getDueDate().isBefore(today);
        BigDecimal notCharged = s.getInterestNotCharged();
        return new InstallmentView(s.getPaymentNumber(), s.getDueDate(), s.getPrincipalAmount(),
                s.getInterestAmount() == null ? null : s.getInterestAmount().subtract(notCharged),
                s.getExpectedAmount().subtract(notCharged), s.getPaidAmount(), s.getPaymentDate(),
                overdue ? "OVERDUE" : status, moratoryDue, notCharged);
    }
}
