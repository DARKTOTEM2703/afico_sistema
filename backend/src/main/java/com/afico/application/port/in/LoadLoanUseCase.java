package com.afico.application.port.in;

import com.afico.domain.model.Loan;

import java.util.List;
import java.util.Optional;

/**
 * Input Port: Load Loan
 */
public interface LoadLoanUseCase {

    Optional<Loan> getLoanById(Long loanId);

    List<Loan> getLoansByClientId(Long clientId);

    List<Loan> getAllActiveLoans();
}
