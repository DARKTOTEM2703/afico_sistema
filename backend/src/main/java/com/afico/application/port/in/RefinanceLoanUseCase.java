package com.afico.application.port.in;

import com.afico.domain.model.Loan;

import java.util.UUID;

/**
 * RefinanceLoanUseCase - Input Port
 * RN-03: Rollover support - handles closing previous loan and creating new one.
 */
public interface RefinanceLoanUseCase {

    Loan refinanceLoan(UUID previousLoanId);
}
