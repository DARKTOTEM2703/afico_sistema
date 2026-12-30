package com.afico.infrastructure.adapter.in.web.dto;

import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.service.LoanFinanceService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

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
        boolean moratoryReviewPending) {

    private static final Set<String> COLLECTABLE = Set.of("ACTIVE", "OVERDUE", "DEFAULTED");

    public static LoanView of(Loan loan, LocalDate today, LoanFinanceService.Summary finance) {
        var client = loan.getClient();
        var collector = loan.getCollector();
        int daysOverdue = daysOverdue(loan, today);
        return new LoanView(
                String.valueOf(loan.getId()), loan.getLoanCode(),
                String.valueOf(client.getId()), client.getFullName(), client.getPhone(), client.getAddress(),
                collector == null ? null : collector.getId().toString(),
                collector == null ? null : collector.getFullName(),
                loan.getAmount(), loan.getInterestRate(), loan.getTotalAmount(), loan.getPaidAmount(), loan.getBalance(),
                loan.getPaymentFrequency(), loan.getPaymentAmount(), loan.getNumberOfInstallments(),
                loan.getStartDate(), loan.getDueDate(), loan.getNextPaymentDate(), loan.getLastPaymentDate(),
                loan.getStatus(), DelinquencyPolicy.statusFor(daysOverdue), daysOverdue,
                loan.getPreviousLoanId() == null ? null : loan.getPreviousLoanId().toString(), loan.getCreatedAt(),
                finance.credit(), finance.moratoryDue(), finance.totalDue(), finance.review());
    }

    public static int daysOverdue(Loan loan, LocalDate today) {
        return COLLECTABLE.contains(loan.getStatus())
                ? DelinquencyPolicy.daysOverdue(loan.getNextPaymentDate(), today) : 0;
    }
}
