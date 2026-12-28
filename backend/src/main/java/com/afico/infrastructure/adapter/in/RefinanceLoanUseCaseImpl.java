package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional
@RequiredArgsConstructor
public class RefinanceLoanUseCaseImpl implements RefinanceLoanUseCase {

    private final SaveLoanPort saveLoanPort;
    private final SaveAmortizationSchedulePort saveAmortizationSchedulePort;
    private final LoanService loanService;

    @Override
    public Loan refinanceLoan(Long previousLoanId) {
        Loan previousLoan = saveLoanPort.findByIdForUpdate(previousLoanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));

        // Validate loan is eligible for refinancing
        if (!"ACTIVE".equals(previousLoan.getStatus()) && !"DEFAULTED".equals(previousLoan.getStatus())) {
            throw new BusinessRuleException("Solo se refinancian préstamos activos o en incumplimiento (estado " + previousLoan.getStatus() + ")");
        }
        
        // Validate outstanding balance
        BigDecimal outstandingBalance = previousLoan.getOutstandingBalance();
        if (outstandingBalance == null || outstandingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("El préstamo no tiene saldo por refinanciar");
        }
        
        // Minimum balance required for refinancing (e.g., at least $100)
        if (outstandingBalance.compareTo(new BigDecimal("100")) < 0) {
            throw new BusinessRuleException("El saldo es menor al mínimo para refinanciar ($100): $" + outstandingBalance);
        }

        // RN-03: Create new loan with refinanced balance
        // Default parameters - These should be configurable or requested by client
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

        // Update previous loan status to ROLLED_OVER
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
