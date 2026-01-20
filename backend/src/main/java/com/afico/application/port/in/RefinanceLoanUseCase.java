package com.afico.application.port.in;

import com.afico.domain.model.Loan;

/**
 * RefinanceLoanUseCase - Input Port
 * Defines the contract for loan refinancing (rollover).
 * Hexagonal Architecture: Application layer depends on this interface.
 *
 * RN-03: Rollover support - handles closing previous loan and creating new one.
 */
public interface RefinanceLoanUseCase {

    /**
     * Refinances an existing loan by rolling over outstanding balance
     * RN-03 Implementation: Creates new loan with previous loan's outstanding balance
     *
     * @param previousLoanId The ID of the loan to be refinanced
     * @return The new Loan created from refinancing
     */
    Loan refinanceLoan(Long previousLoanId);
}
