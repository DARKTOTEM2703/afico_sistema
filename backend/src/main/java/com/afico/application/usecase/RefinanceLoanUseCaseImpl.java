package com.afico.application.usecase;

import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.application.port.out.LedgerPort;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.model.Loan;
import com.afico.domain.service.Amortization;
import com.afico.domain.service.LoanLedger;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class RefinanceLoanUseCaseImpl implements RefinanceLoanUseCase {

    private final SaveLoanPort saveLoanPort;
    private final SaveAmortizationSchedulePort saveAmortizationSchedulePort;
    private final LoanService loanService;
    private final LoanAccounts accounts;
    private final LedgerPort ledgers;

    @Override
    public Loan refinanceLoan(Long previousLoanId, UUID actor) {
        LoanLedger ledger = accounts.lock(previousLoanId, actor);
        Loan previousLoan = ledger.loan();

        // Validate loan is eligible for refinancing
        if (!"ACTIVE".equals(previousLoan.getStatus()) && !"DEFAULTED".equals(previousLoan.getStatus())) {
            throw new BusinessRuleException("Solo se refinancian préstamos activos o en incumplimiento (estado " + previousLoan.getStatus() + ")");
        }

        LocalDate today = accounts.today();
        ledger.applyDueAdvance(today);
        // Sobre saldos: se traslada lo mismo que costaría liquidar hoy, sin interés que todavía no se genera
        boolean onBalances = previousLoan.getInterestMethod() == Amortization.Method.AMORTIZED;
        BigDecimal outstandingBalance;
        if (onBalances) {
            outstandingBalance = ledger.payoffQuote(today).amount();
        } else {
            BigDecimal moratory = ledger.moratoryDue(today);
            if (moratory.signum() > 0) {
                // Si la mora se capitaliza o se perdona es una decisión del dueño: no se resuelve sola
                throw new BusinessRuleException("Hay interés moratorio por cobrar ($" + moratory
                        + "). Cóbrelo antes de refinanciar.");
            }
            outstandingBalance = previousLoan.getOutstandingBalance();
        }

        // Validate outstanding balance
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
        LoanLedger.Payoff payoff = null;
        if (onBalances) {
            payoff = ledger.closeForRefinance(today);
        } else {
            ledger.consumeAdvance(today);
        }
        previousLoan.setStatus("ROLLED_OVER");
        accounts.save(ledger);

        Loan savedNewLoan = saveLoanPort.saveLoan(newLoan);
        if (savedNewLoan.getSchedule() != null && !savedNewLoan.getSchedule().isEmpty()) {
            savedNewLoan.getSchedule().forEach(s -> s.setLoanId(savedNewLoan.getId()));
            saveAmortizationSchedulePort.saveSchedules(savedNewLoan.getSchedule());
        }
        if (payoff != null) {
            ledgers.saveSettlement(previousLoanId,
                    LedgerPort.Settlement.of("REFINANCE", payoff, null, savedNewLoan.getId()), actor);
        }
        return savedNewLoan;
    }
}
