package com.afico.application.port.in;

import com.afico.domain.model.Loan;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CreateLoanUseCase - Input Port
 * Defines the contract for creating a new loan.
 * Hexagonal Architecture: Application layer depends on this interface.
 */
public interface CreateLoanUseCase {

    /**
     * Creates and processes a new loan application
     *
     * @param clientId The ID of the client requesting the loan (Long)
     * @param principalAmount The requested loan amount
     * @param interestRate Annual interest rate (%)
     * @param frequency Payment frequency (DAILY, WEEKLY, MONTHLY)
     * @param numberOfInstallments Number of payment installments
     * @param startDate Fecha de la primera cuota
     * @param collectorId Cobrador asignado (opcional)
     * @return The created Loan with generated amortization schedule
     */
    Loan createLoan(Long clientId, BigDecimal principalAmount, BigDecimal interestRate,
                    String frequency, int numberOfInstallments, LocalDate startDate, java.util.UUID collectorId);
}
