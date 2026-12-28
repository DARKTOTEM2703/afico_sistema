package com.afico.infrastructure.adapter.in.web.dto;

import com.afico.infrastructure.adapters.out.persistence.entity.PaymentSchedule;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InstallmentView(int number, LocalDate dueDate, BigDecimal principal, BigDecimal interest,
                              BigDecimal expectedAmount, BigDecimal paidAmount, LocalDate paymentDate, String status) {

    public static InstallmentView of(PaymentSchedule s, LocalDate today) {
        boolean overdue = !"PAID".equals(s.getStatus()) && s.getDueDate().isBefore(today);
        return new InstallmentView(s.getPaymentNumber(), s.getDueDate(), s.getPrincipalAmount(), s.getInterestAmount(),
                s.getExpectedAmount(), s.getPaidAmount(), s.getPaymentDate(), overdue ? "OVERDUE" : s.getStatus());
    }
}
