package com.afico.application.usecase;

import com.afico.application.port.out.AdjustmentPort;
import com.afico.application.port.out.SavePaymentPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import com.afico.domain.model.LoanAdjustment;
import com.afico.domain.model.LoanAdjustment.Type;
import com.afico.domain.model.Movement;
import com.afico.domain.model.Payment;
import com.afico.domain.service.LoanLedger;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Devoluciones de dinero: solicitud, autorización por otra persona y registro del comprobante.
 * No devuelve dinero por sí mismo ni llama a la pasarela: registra lo que la oficina hizo y concilió.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class AdjustmentService {

    /** Lo que cambiaría en el préstamo si la devolución se registra hoy. */
    public record Effect(BigDecimal balanceBefore, BigDecimal balanceAfter, BigDecimal creditBefore,
                         BigDecimal creditAfter, BigDecimal moratoryBefore, BigDecimal moratoryAfter,
                         List<Integer> reopenedInstallments) {
    }

    private final LoanAccounts accounts;
    private final AdjustmentPort adjustments;
    private final SavePaymentPort payments;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Effect preview(Long loanId, Type type, Long paymentId, BigDecimal amount) {
        LoanLedger ledger = accounts.read(loanId);
        ledger.applyDueAdvance(accounts.today());
        check(ledger, type, paymentId, amount, null);
        Loan loan = ledger.loan();
        BigDecimal balance = loan.getOutstandingBalance();
        BigDecimal credit = loan.getAdvanceAmount();
        BigDecimal moratory = ledger.moratoryDue(accounts.today());
        int before = ledger.added().size();
        apply(ledger, type, paymentId, amount, null);
        List<Integer> reopened = ledger.added().stream().skip(before)
                .filter(m -> m.kind() == Movement.Kind.REVERSAL && m.installment() != null)
                .map(Movement::installment).distinct().sorted()
                // Solo las que quedarían sin cubrir (el saldo a favor puede volver a cubrirlas)
                .filter(number -> loan.getSchedule().stream().anyMatch(i -> i.getInstallmentNumber() == number
                        && i.getPaidAmount().compareTo(i.getTotalAmount()) < 0))
                .toList();
        return new Effect(balance, loan.getOutstandingBalance(), credit, loan.getAdvanceAmount(), moratory,
                ledger.moratoryDue(accounts.today()), reopened);
    }

    public LoanAdjustment request(Long loanId, Type type, Long paymentId, BigDecimal amount, String reason,
                                  UUID user) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Indique el motivo de la devolución");
        }
        LoanLedger ledger = accounts.lock(loanId, user);
        ledger.applyDueAdvance(accounts.today());
        Long source = type == Type.PAYMENT_REFUND ? paymentId : null;
        check(ledger, type, source, amount, null);
        apply(ledger, type, source, amount, null); // ensayo sin guardar: lo que no se pueda revertir no se solicita
        return adjustments.save(LoanAdjustment.request(loanId, source, type, amount.setScale(2), reason.trim(), user,
                LocalDateTime.now(clock)));
    }

    public LoanAdjustment authorize(Long loanId, Long id, UUID user, LoanAdjustment.CashSource source) {
        LoanAdjustment adjustment = locked(accounts.lock(loanId, user), id);
        if (adjustment.status() != LoanAdjustment.Status.REQUESTED) {
            throw new BusinessRuleException("La solicitud ya no está pendiente de autorización");
        }
        if (user.equals(adjustment.requestedBy())) {
            throw new BusinessRuleException("La devolución la debe autorizar una persona distinta a quien la pidió");
        }
        boolean refund = adjustment.type() == Type.PAYMENT_REFUND;
        if (refund && source == null) {
            throw new BusinessRuleException("Indique quién entrega el dinero: la oficina, el cobrador o si fue "
                    + "error de captura");
        }
        return adjustments.save(adjustment.authorized(user, LocalDateTime.now(clock), refund ? source : null));
    }

    public LoanAdjustment reject(Long loanId, Long id, UUID user, String note) {
        LoanAdjustment adjustment = locked(accounts.lock(loanId, user), id);
        if (!adjustment.open()) {
            throw new BusinessRuleException("La solicitud ya está cerrada");
        }
        return adjustments.save(adjustment.rejected(note));
    }

    /** Registra la devolución ya hecha, con su comprobante. Solo se puede una vez. */
    public LoanAdjustment execute(Long loanId, Long id, UUID user, String reference) {
        if (reference == null || reference.isBlank()) {
            throw new BusinessRuleException("Capture el comprobante o la referencia para conciliar");
        }
        LoanLedger ledger = accounts.lock(loanId, user);
        LoanAdjustment adjustment = locked(ledger, id);
        if (adjustment.status() != LoanAdjustment.Status.AUTHORIZED) {
            throw new BusinessRuleException("Solo se aplica una solicitud autorizada y pendiente");
        }
        ledger.applyDueAdvance(accounts.today());
        check(ledger, adjustment.type(), adjustment.paymentId(), adjustment.amount(), id);
        BigDecimal surplusBefore = ledger.surplus();
        int before = ledger.added().size();
        apply(ledger, adjustment.type(), adjustment.paymentId(), adjustment.amount(), id);
        updatePayments(ledger, before, adjustment.amount().subtract(surplusBefore.subtract(ledger.surplus())));
        accounts.save(ledger);
        return adjustments.save(adjustment.executed(user, LocalDateTime.now(clock), reference.trim()));
    }

    @Transactional(readOnly = true)
    public List<LoanAdjustment> list(Long loanId) {
        return adjustments.findByLoanId(loanId);
    }

    // ==================== Interno ====================

    /** La pasarela reporta dinero devuelto que todavía no está registrado: se abre la solicitud. */
    public void detected(LoanLedger ledger, Long paymentId, BigDecimal reportedTotal) {
        Long loanId = ledger.loan().getId();
        BigDecimal pending = reportedTotal.subtract(ledger.refunded(paymentId))
                .subtract(requested(loanId, paymentId, Type.PAYMENT_REFUND, null));
        if (pending.signum() > 0) {
            adjustments.save(LoanAdjustment.request(loanId, paymentId, Type.PAYMENT_REFUND, pending.setScale(2),
                    "La pasarela reporta un reembolso parcial", null, LocalDateTime.now(clock)));
        }
    }

    /** La pasarela devolvió el pago completo: las solicitudes abiertas sobre él ya no aplican. */
    public void closeRequestsFor(Long loanId, Long paymentId) {
        adjustments.findByLoanId(loanId).stream()
                .filter(a -> a.open() && paymentId.equals(a.paymentId()))
                .forEach(a -> adjustments.save(a.rejected("Cubierta por el reembolso total de la pasarela")));
    }

    private LoanAdjustment locked(LoanLedger ledger, Long id) {
        return adjustments.findById(id)
                .filter(a -> a.loanId().equals(ledger.loan().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
    }

    /** Impide devolver más de lo que hay, contando lo que ya está solicitado. */
    private void check(LoanLedger ledger, Type type, Long paymentId, BigDecimal amount, Long excluding) {
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            throw new BusinessRuleException("El importe debe ser mayor a cero y con máximo dos decimales");
        }
        Loan loan = ledger.loan();
        BigDecimal available;
        if (type == Type.ADVANCE_RETURN) {
            available = loan.getAdvanceAmount();
        } else if (type == Type.MORATORY_WAIVER) {
            available = ledger.moratoryDue(accounts.today());
        } else {
            Payment payment = paymentId == null ? null : payments.findById(paymentId).orElse(null);
            if (payment == null || !payment.getLoanId().equals(loan.getId())
                    || !Payment.STATUS_COMPLETED.equals(payment.getStatus())) {
                throw new BusinessRuleException("Elija un pago confirmado de este préstamo");
            }
            available = payment.getAmount().subtract(ledger.refunded(paymentId));
            // Préstamo refinanciado o cancelado: sus cuotas ya no se reabren, solo sale dinero sin aplicar
            if (!loan.acceptsPayments() && !"PAID".equals(loan.getStatus())) {
                available = available.min(ledger.unusedByPayment().getOrDefault(paymentId, BigDecimal.ZERO));
            }
        }
        available = available.subtract(requested(loan.getId(), paymentId, type, excluding));
        if (amount.compareTo(available) > 0) {
            throw new BusinessRuleException("Solo se pueden "
                    + (type == Type.MORATORY_WAIVER ? "condonar" : "devolver") + " $" + available.max(BigDecimal.ZERO)
                    + " (se descuenta lo ya registrado o solicitado)");
        }
    }

    private BigDecimal requested(Long loanId, Long paymentId, Type type, Long excluding) {
        return adjustments.findByLoanId(loanId).stream()
                .filter(a -> a.open() && a.type() == type && !a.id().equals(excluding)
                        && (type != Type.PAYMENT_REFUND || a.paymentId().equals(paymentId)))
                .map(LoanAdjustment::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void apply(LoanLedger ledger, Type type, Long paymentId, BigDecimal amount, Long adjustmentId) {
        if (type == Type.ADVANCE_RETURN) {
            ledger.returnAdvance(amount, adjustmentId, accounts.today());
            return;
        }
        if (type == Type.MORATORY_WAIVER) {
            ledger.waiveMoratory(amount, adjustmentId, accounts.today());
            return;
        }
        BigDecimal applied = payments.findById(paymentId).map(Payment::getAppliedAmount).orElse(null);
        ledger.refund(paymentId, amount, applied == null ? BigDecimal.ZERO : applied, adjustmentId, accounts.today());
    }

    /** El pago conserva su importe original; lo aplicado baja en lo que dejó de contar para el préstamo. */
    private void updatePayments(LoanLedger ledger, int from, BigDecimal counted) {
        BigDecimal remaining = counted.max(BigDecimal.ZERO);
        for (Movement movement : ledger.added().subList(from, ledger.added().size())) {
            if (movement.kind() != Movement.Kind.REFUND || movement.paymentId() == null) {
                continue;
            }
            Payment payment = payments.findById(movement.paymentId()).orElseThrow();
            BigDecimal applied = payment.getAppliedAmount() == null ? BigDecimal.ZERO : payment.getAppliedAmount();
            BigDecimal part = remaining.min(movement.amount().negate()).min(applied);
            remaining = remaining.subtract(part);
            payment.setAppliedAmount(applied.subtract(part));
            if (ledger.refunded(payment.getId()).compareTo(payment.getAmount()) >= 0) {
                payment.setStatus(Payment.STATUS_REFUNDED);
                payment.setAppliedAmount(BigDecimal.ZERO);
            }
            payments.savePayment(payment);
        }
    }
}
