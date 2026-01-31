package com.afico.application.port.in;

import com.afico.domain.model.Loan;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Input Port: Load Loan
 */
public interface LoadLoanUseCase {

    Optional<Loan> getLoanById(UUID loanId);

    List<Loan> getLoansByClientId(UUID clientId);

    List<Loan> getAllActiveLoans();
}
