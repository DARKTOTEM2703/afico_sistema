package com.afico.application.port.in;

import com.afico.application.dto.LoanConditions;
import com.afico.domain.model.Loan;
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
     * @param conditions Capital, tasa, frecuencia, método de cálculo y plazo
     * @param startDate Fecha de la primera cuota
     * @param collectorId Cobrador asignado (opcional)
     * @return The created Loan with generated amortization schedule
     */
    Loan createLoan(Long clientId, LoanConditions conditions, LocalDate startDate, java.util.UUID collectorId);
}
