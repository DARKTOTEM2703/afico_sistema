package com.afico.infrastructure.adapter.in.web.dto;

import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.service.LoanFinanceService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Representación única del préstamo en la API. El atraso se calcula al leer, no se confía en un valor guardado. */
public record LoanView(
        String id,
        String loanCode,
        String clientId,
        String clientName,
        String clientPhone,
        String clientAddress,
        String collectorId,
        String collectorName,
        BigDecimal amount,
        BigDecimal interestRate,
        String interestMethod,
        Integer termMonths,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal balance,
        String paymentFrequency,
        BigDecimal paymentAmount,
        Integer numberOfInstallments,
        LocalDate startDate,
        LocalDate dueDate,
        LocalDate nextPaymentDate,
        LocalDate lastPaymentDate,
        String status,
        String paymentStatus,
        int daysOverdue,
        String previousLoanId,
        LocalDateTime createdAt,
        BigDecimal creditBalance,
        BigDecimal moratoryDue,
        BigDecimal totalDue,
        boolean moratoryReviewPending,
        /** Interés pactado que no se cobra por haber liquidado antes; totalAmount ya lo descuenta. */
        BigDecimal interestNotCharged) {

    public static LoanView of(Loan loan, LocalDate today, LoanFinanceService.Summary finance,
                              DelinquencyPolicy.Ranges ranges) {
        var client = loan.getClient();
        var collector = loan.getCollector();
        int daysOverdue = daysOverdue(loan, today);
        return new LoanView(
                String.valueOf(loan.getId()), loan.getLoanCode(),
                String.valueOf(client.getId()), client.getFullName(), client.getPhone(), client.getAddress(),
                collector == null ? null : collector.getId().toString(),
                collector == null ? null : collector.getFullName(),
                loan.getAmount(), loan.getInterestRate(), loan.getInterestMethod(), loan.getTermMonths(),
                loan.getTotalAmount().subtract(loan.getInterestNotCharged()), loan.getPaidAmount(), loan.getBalance(),
                loan.getPaymentFrequency(), loan.getPaymentAmount(), loan.getNumberOfInstallments(),
                loan.getStartDate(), loan.getDueDate(), loan.getNextPaymentDate(), loan.getLastPaymentDate(),
                loan.getStatus(), DelinquencyPolicy.levelFor(loan.getStatus(), daysOverdue, ranges), daysOverdue,
                loan.getPreviousLoanId() == null ? null : loan.getPreviousLoanId().toString(), loan.getCreatedAt(),
                finance.credit(), finance.moratoryDue(), finance.totalDue(), finance.review(),
                loan.getInterestNotCharged());
    }

    public static int daysOverdue(Loan loan, LocalDate today) {
        return DelinquencyPolicy.daysOverdue(loan.getStatus(), loan.getNextPaymentDate(), loan.getDueDate(),
                loan.getBalance(), today);
    }
}
