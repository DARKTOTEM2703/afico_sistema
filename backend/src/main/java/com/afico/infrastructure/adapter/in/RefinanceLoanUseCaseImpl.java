package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class RefinanceLoanUseCaseImpl implements RefinanceLoanUseCase {

    private final SaveLoanPort saveLoanPort;
    private final SaveAmortizationSchedulePort saveAmortizationSchedulePort;
    private final LoanService loanService;

    @Override
    public Loan refinanceLoan(UUID previousLoanId) {
        Loan previousLoan = saveLoanPort.findById(previousLoanId)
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

        Loan savedNewLoan = saveLoanPort.saveLoan(newLoan);
        if (savedNewLoan.getSchedule() != null && !savedNewLoan.getSchedule().isEmpty()) {
            savedNewLoan.getSchedule().forEach(s -> s.setLoanId(savedNewLoan.getId()));
            saveAmortizationSchedulePort.saveSchedules(savedNewLoan.getSchedule());
        }
        return savedNewLoan;
    }
}
