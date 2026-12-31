package com.afico.application.usecase;

import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanLedger;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@Transactional
@RequiredArgsConstructor
public class RefinanceLoanUseCaseImpl implements RefinanceLoanUseCase {

    private final SaveLoanPort saveLoanPort;
    private final SaveAmortizationSchedulePort saveAmortizationSchedulePort;
    private final LoanService loanService;
    private final LoanAccounts accounts;

    @Override
    public Loan refinanceLoan(Long previousLoanId) {
        LoanLedger ledger = accounts.lock(previousLoanId, null);
        Loan previousLoan = ledger.loan();

        // Validate loan is eligible for refinancing
        if (!"ACTIVE".equals(previousLoan.getStatus()) && !"DEFAULTED".equals(previousLoan.getStatus())) {
            throw new BusinessRuleException("Solo se refinancian préstamos activos o en incumplimiento (estado " + previousLoan.getStatus() + ")");
        }

        LocalDate today = accounts.today();
        ledger.applyDueAdvance(today);
        BigDecimal moratory = ledger.moratoryDue(today);
        if (moratory.signum() > 0) {
            // Si la mora se capitaliza o se perdona es una decisión del dueño: no se resuelve sola
            throw new BusinessRuleException("Hay interés moratorio por cobrar ($" + moratory
                    + "). Cóbrelo antes de refinanciar.");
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
                previousLoan.getInterestRate(), // Could be renegotiated
                today
        );
        newLoan.setGrantedOn(today);

        // Generate new amortization schedule
        // RN-01: Will skip Sundays if DAILY frequency
        loanService.generateAmortizationSchedule(newLoan);

        // Update previous loan status to ROLLED_OVER. El saldo a favor ya descontado se aplica a sus cuotas
        ledger.consumeAdvance(today);
        previousLoan.setStatus("ROLLED_OVER");
        accounts.save(ledger);

        Loan savedNewLoan = saveLoanPort.saveLoan(newLoan);
        if (savedNewLoan.getSchedule() != null && !savedNewLoan.getSchedule().isEmpty()) {
            savedNewLoan.getSchedule().forEach(s -> s.setLoanId(savedNewLoan.getId()));
            saveAmortizationSchedulePort.saveSchedules(savedNewLoan.getSchedule());
        }
        return savedNewLoan;
    }
}
