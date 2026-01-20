package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

/**
 * RefinanceLoanUseCaseImpl - Input Port Implementation (Application Service)
 * Hexagonal Architecture: Orchestrates domain and output ports.
 * Implements the RefinanceLoanUseCase interface.
 *
 * RN-03: Loan refinancing (rollover) implementation.
 * Closes previous loan and creates new loan with outstanding balance.
 */
@Service
@Transactional
public class RefinanceLoanUseCaseImpl implements RefinanceLoanUseCase {

    @Autowired
    private SaveLoanPort saveLoanPort;

    @Autowired
    private LoanService loanService;

    @Override
    public Loan refinanceLoan(Long previousLoanId) {
        // Load the loan to be refinanced
        Loan previousLoan = saveLoanPort.loadLoanById(previousLoanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found: " + previousLoanId));

        // TODO: Validate loan is eligible for refinancing
        // TODO: Check that loan is not already ROLLED_OVER
        // TODO: Validate outstanding balance

        BigDecimal outstandingBalance = previousLoan.getOutstandingBalance();

        // RN-03: Create new loan with refinanced balance
        // Default parameters - TODO: These should be configurable or requested by client
        Loan newLoan = loanService.handleLoanRefinancing(
                previousLoan,
                outstandingBalance,
                previousLoan.getFrequency(), // Keep same frequency or allow change
                previousLoan.getNumberOfInstallments(), // Could be renegotiated
                previousLoan.getInterestRate() // Could be renegotiated
        );

        // Generate new amortization schedule
        // RN-01: Will skip Sundays if DAILY frequency
        loanService.generateAmortizationSchedule(newLoan);

        // TODO: Update previous loan status to ROLLED_OVER
        previousLoan.setStatus("ROLLED_OVER");
        saveLoanPort.saveLoan(previousLoan);

        // Persist new refinanced loan
        Loan savedNewLoan = saveLoanPort.saveLoan(newLoan);

        // TODO: Create audit entry for refinancing event
        // TODO: Apply any refinancing fees or penalties

        return savedNewLoan;
    }
}
