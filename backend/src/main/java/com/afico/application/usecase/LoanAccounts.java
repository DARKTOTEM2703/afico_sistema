package com.afico.application.usecase;

import com.afico.application.port.out.AdjustmentPort;
import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.port.out.LedgerPort;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Loan;
import com.afico.domain.model.LoanAdjustment;
import com.afico.domain.service.LoanLedger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Abre y guarda el libro de un préstamo. Todo cambio de dinero pasa por aquí con el préstamo bloqueado. */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoanAccounts {

    private final SaveLoanPort loans;
    private final SaveAmortizationSchedulePort schedules;
    private final LedgerPort ledgers;
    private final PlatformTransactionManager transactions;
    private final BusinessCalendar calendar;
    private final AdjustmentPort adjustments;

    /** Con dinero por devolver sin resolver no se sabe cuánto se debe: no se liquida ni se refinancia. */
    public void requireNoOpenRefunds(Long loanId) {
        if (adjustments.findByLoanId(loanId).stream()
                .anyMatch(a -> a.open() && a.type() != LoanAdjustment.Type.MORATORY_WAIVER)) {
            throw new BusinessRuleException("El préstamo tiene una devolución abierta: aplíquela o rechácela antes "
                    + "de liquidar o refinanciar");
        }
    }

    public LocalDate today() {
        return calendar.today();
    }

    /** Bloquea el préstamo hasta el fin de la transacción. */
    public LoanLedger lock(Long loanId, UUID actor) {
        return open(loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado")), actor);
    }

    /** Copia sin bloqueo para consultar o previsualizar: lo que se haga con ella no se guarda. */
    public LoanLedger read(Long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
        loan.setSchedule(schedules.findByLoanId(loanId));
        return open(loan, null);
    }

    /** Guarda una sola vez los cambios de un libro abierto con {@link #lock}. */
    @Transactional
    public void save(LoanLedger ledger) {
        Loan loan = ledger.loan();
        ledgers.append(ledger.added());
        ledgers.saveCharges(loan.getId(), ledger.charges());
        schedules.saveSchedules(loan.getSchedule());
        loans.saveLoan(loan);
        if (ledger.payoffVoided()) {
            ledgers.voidSettlements(loan.getId(), ledger.actor());
        }
    }

    /** Lo máximo que se puede cobrar hoy: saldo más mora. */
    @Transactional(readOnly = true)
    public BigDecimal totalDue(Long loanId) {
        LoanLedger ledger = read(loanId);
        ledger.applyDueAdvance(today());
        return ledger.totalDue(today());
    }

    /**
     * Aplica el saldo a favor a las cuotas que ya vencieron, cada préstamo en su propia transacción: si uno
     * falla se anota y se sigue con los demás. El registro no lleva datos del cliente ni el mensaje del error.
     */
    public void applyDueAdvances() {
        for (Long id : ledgers.loansWithDueAdvance(today())) {
            try {
                new TransactionTemplate(transactions).executeWithoutResult(status -> {
                    LoanLedger ledger = lock(id, null);
                    ledger.applyDueAdvance(today());
                    if (!ledger.added().isEmpty()) {
                        save(ledger);
                        log.info("Saldo a favor aplicado a cuotas vencidas: préstamo={}", id);
                    }
                });
            } catch (RuntimeException e) {
                log.error("No se pudo aplicar el saldo a favor vencido: préstamo={} error={}", id,
                        e.getClass().getSimpleName());
            }
        }
    }

    private LoanLedger open(Loan loan, UUID actor) {
        return new LoanLedger(loan, ledgers.movements(loan.getId()), ledgers.terms(loan.getId()), actor, today());
    }
}
