package com.afico.domain.service;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.Movement;
import com.afico.domain.model.Movement.Allocation;
import com.afico.domain.model.Movement.Concept;
import com.afico.domain.model.Movement.Kind;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Único lugar que mueve dinero dentro de un préstamo. Trabaja sobre el préstamo y su historial y deja
 * anotado cada movimiento; no guarda nada por sí mismo, así que también sirve para mostrar el desglose
 * antes de confirmar.
 *
 * Orden en cada cuota, de la más antigua a la más reciente: interés ordinario, interés moratorio y capital.
 * Lo que sobra queda como saldo a favor y se aplica a cada cuota el día que vence.
 */
public class LoanLedger {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    /** Cálculo de mora con el que se cobró algo. */
    public record Charge(Long paymentId, MoratoryInterest.Accrual accrual, BigDecimal charged) {
    }

    private final Loan loan;
    private final List<Movement> history;
    private final List<Movement> added = new ArrayList<>();
    private final List<Charge> charges = new ArrayList<>();
    private final MoratoryTerms terms;
    private final UUID actor;
    private final LocalDate today;

    public LoanLedger(Loan loan, List<Movement> history, MoratoryTerms terms, UUID actor, LocalDate today) {
        this.loan = loan;
        this.history = new ArrayList<>(history);
        this.terms = terms;
        this.actor = actor;
        this.today = today;
    }

    public Loan loan() {
        return loan;
    }

    public MoratoryTerms terms() {
        return terms;
    }

    public List<Movement> added() {
        return List.copyOf(added);
    }

    public List<Charge> charges() {
        return List.copyOf(charges);
    }

    public List<Movement> movements() {
        return List.copyOf(history);
    }

    // ==================== Consultas ====================

    /** Mora exigible a la fecha; 0 si el contrato no está completo. */
    public BigDecimal moratoryDue(LocalDate on) {
        if (!loan.acceptsPayments()) {
            return ZERO;
        }
        return loan.getSchedule().stream()
                .map(i -> MoratoryInterest.due(i, history, terms, on))
                .reduce(ZERO, BigDecimal::add);
    }

    /** Lo que falta para dejar el préstamo en cero: saldo más mora. */
    public BigDecimal totalDue(LocalDate on) {
        return loan.getOutstandingBalance().add(moratoryDue(on));
    }

    /** Parte del saldo a favor que excede lo que falta por cubrir: dinero que no tiene destino. */
    public BigDecimal surplus() {
        return loan.getAdvanceAmount().subtract(countedAdvance()).max(ZERO);
    }

    /** Dinero de cada pago que sigue sin aplicar. Solo pagos registrados con historial. */
    public Map<Long, BigDecimal> unusedByPayment() {
        Map<Long, BigDecimal> unused = new LinkedHashMap<>();
        history.stream().filter(m -> m.kind() == Kind.RECEIPT)
                .forEach(m -> unused.merge(m.paymentId(), m.amount(), BigDecimal::add));
        for (Movement m : history) {
            if (m.paymentId() == null || !unused.containsKey(m.paymentId())) {
                continue;
            }
            if (m.kind() == Kind.APPLICATION || m.kind() == Kind.REVERSAL) {
                unused.merge(m.paymentId(), m.amount().negate(), BigDecimal::add);
            } else if (m.kind() == Kind.REFUND) {
                unused.merge(m.paymentId(), m.amount(), BigDecimal::add);
            }
        }
        return unused;
    }

    public BigDecimal refunded(Long paymentId) {
        return history.stream()
                .filter(m -> m.kind() == Kind.REFUND && paymentId.equals(m.paymentId()))
                .map(m -> m.amount().negate())
                .reduce(ZERO, BigDecimal::add);
    }

    // ==================== Operaciones ====================

    /** Aplica el saldo a favor a las cuotas que ya vencieron o vencen hoy, con fecha de su vencimiento. */
    public void applyDueAdvance(LocalDate upTo) {
        if (!loan.acceptsPayments() || loan.getAdvanceAmount().signum() == 0) {
            return;
        }
        BigDecimal before = counted();
        for (AmortizationSchedule installment : ordered()) {
            if (!installment.getDueDate().isAfter(upTo)) {
                fromAdvance(installment, Allocation.ADVANCE, installment.getDueDate());
            }
        }
        loan.credit(counted().subtract(before));
        settle(upTo);
    }

    /**
     * Deshace las aplicaciones automáticas de saldo a favor con fecha posterior a la indicada (ocurrieron al
     * adelantar la fecha simulada): el dinero vuelve a ser saldo a favor. Los pagos y devoluciones que alguien
     * registró se conservan. Nada se borra: se anotan reversos.
     */
    public void undoAdvanceAfter(LocalDate date) {
        if (!loan.acceptsPayments() && !"PAID".equals(loan.getStatus())) {
            return;
        }
        record Applied(Long paymentId, Concept concept, LocalDate on) {
        }
        BigDecimal before = counted();
        BigDecimal returned = ZERO;
        for (AmortizationSchedule installment : newestFirst(ordered())) {
            int number = installment.getInstallmentNumber();
            Map<Applied, BigDecimal> future = new LinkedHashMap<>();
            history.stream()
                    .filter(m -> m.allocation() == Allocation.ADVANCE && m.date().isAfter(date)
                            && Objects.equals(number, m.installment()))
                    .forEach(m -> future.merge(new Applied(m.paymentId(), m.concept(), m.date()), m.amount(),
                            BigDecimal::add));
            for (var entry : future.entrySet()) {
                Applied applied = entry.getKey();
                BigDecimal part = entry.getValue()
                        .min(net(applied.paymentId(), applied.concept(), installment))
                        .min(installment.getPaidAmount());
                if (part.signum() > 0) {
                    InstallmentAllocator.revert(List.of(installment), part);
                    add(Kind.REVERSAL, applied.paymentId(), null, applied.concept(), Allocation.ADVANCE, number,
                            part.negate(), applied.on());
                    returned = returned.add(part);
                }
            }
            if (!future.isEmpty()) {
                interestFirst(installment, null, date);
            }
        }
        if (returned.signum() == 0) {
            return;
        }
        loan.setAdvanceAmount(loan.getAdvanceAmount().add(returned));
        loan.credit(counted().subtract(before));
        settle(date);
    }

    /** Al cerrar un préstamo por refinanciamiento, el saldo a favor que ya contaba se aplica a sus cuotas. */
    public void consumeAdvance(LocalDate on) {
        BigDecimal before = counted();
        ordered().forEach(i -> fromAdvance(i, Allocation.PREPAYMENT, on));
        loan.credit(counted().subtract(before));
        loan.refreshNextPaymentDate();
    }

    /** Recibe el dinero de un pago y lo reparte. */
    public void receive(Long paymentId, BigDecimal amount, LocalDate on) {
        if (!loan.acceptsPayments()) {
            add(Kind.RECEIPT, paymentId, null, null, null, null, amount, on);
            loan.setAdvanceAmount(loan.getAdvanceAmount().add(amount)); // nada que cubrir: queda por devolver
            return;
        }
        applyDueAdvance(on);
        add(Kind.RECEIPT, paymentId, null, null, null, null, amount, on);
        loan.setLastPaymentDate(on);
        if (loan.getSchedule().isEmpty()) {
            receiveWithoutSchedule(paymentId, amount, on);
            return;
        }

        BigDecimal before = counted();
        BigDecimal remaining = amount;
        for (AmortizationSchedule installment : ordered()) {
            if (installment.getDueDate().isAfter(on) || remaining.signum() == 0) {
                continue;
            }
            BigDecimal interest = installment.getInterestAmount().subtract(installment.getPaidAmount()).max(ZERO);
            remaining = remaining.subtract(toInstallment(installment, paymentId, remaining.min(interest),
                    Allocation.DUE, on));
            remaining = remaining.subtract(toMoratory(installment, paymentId, remaining, on));
            remaining = remaining.subtract(toInstallment(installment, paymentId, remaining.min(pending(installment)),
                    Allocation.DUE, on));
        }

        BigDecimal held = loan.getAdvanceAmount().add(remaining);
        loan.setAdvanceAmount(held);
        BigDecimal ahead = scheduledPending();
        // Si el dinero alcanza para todo lo que falta, el préstamo se liquida (pago anticipado total)
        if (remaining.signum() > 0 && ahead.signum() > 0 && held.compareTo(ahead) >= 0) {
            ordered().forEach(i -> fromAdvance(i, Allocation.PREPAYMENT, on));
        }
        loan.credit(counted().subtract(before));
        settle(on);
    }

    /**
     * Devuelve parte o todo un pago: primero de lo que no se había aplicado y después deshaciendo exactamente
     * lo que ese pago cubrió (empezando por la cuota más reciente). Nada se borra: se anotan reversos.
     *
     * El préstamo nunca se queda con dinero devuelto: si no se encuentra todo lo que hay que quitar, se rechaza.
     *
     * @param appliedWithoutHistory lo que aplicó al préstamo un pago anterior al historial de movimientos
     * @throws BusinessRuleException si no se puede revertir con exactitud
     */
    public void refund(Long paymentId, BigDecimal amount, BigDecimal appliedWithoutHistory, Long adjustmentId,
                       LocalDate on) {
        boolean tracked = history.stream()
                .anyMatch(m -> m.kind() == Kind.RECEIPT && paymentId.equals(m.paymentId()));
        BigDecimal unused = tracked ? unusedByPayment().get(paymentId).max(ZERO) : ZERO;
        BigDecimal before = counted();
        // Dinero del saldo que no está en ninguna cuota ni es de un pago con historial (anterior a V17)
        BigDecimal outsideSchedule = loan.getTotalPaid().subtract(before).subtract(trackedBalance()).max(ZERO);
        BigDecimal fromUnused = amount.min(unused).min(loan.getAdvanceAmount());
        loan.setAdvanceAmount(loan.getAdvanceAmount().subtract(fromUnused));
        BigDecimal rest = amount.subtract(fromUnused);
        BigDecimal unsplit = ZERO;

        if (rest.signum() > 0 && (loan.acceptsPayments() || "PAID".equals(loan.getStatus()))) {
            BigDecimal owed = tracked ? rest : rest.min(appliedWithoutHistory).max(ZERO);
            BigDecimal left = owed;
            if (loan.getSchedule().isEmpty()) {
                BigDecimal own = tracked ? left.min(applied(paymentId, Concept.BALANCE)).max(ZERO) : ZERO;
                unsplit = own.add(left.subtract(own).min(outsideSchedule));
                left = left.subtract(unsplit);
            } else {
                if (tracked) {
                    left = left.subtract(reverseOwn(paymentId, left, adjustmentId, on));
                }
                // Pago anterior al historial, o dinero suyo que una devolución anterior tomó de otra cuota
                left = left.subtract(releaseUntracked(paymentId, left, adjustmentId, on));
                unsplit = left.min(outsideSchedule);
                left = left.subtract(unsplit);
            }
            if (left.signum() > 0) {
                throw new BusinessRuleException("No se puede revertir con exactitud: faltan $" + left.toPlainString()
                        + " por localizar en el préstamo. No se registró la devolución; requiere conciliación manual.");
            }
            if (unsplit.signum() > 0) {
                add(Kind.REVERSAL, paymentId, adjustmentId, Concept.BALANCE, null, null, unsplit.negate(), on);
            }
        }
        add(Kind.REFUND, paymentId, adjustmentId, null, null, null, amount.negate(), on);
        loan.credit(counted().subtract(before).subtract(unsplit));
        // Si se reabrió una cuota vencida y queda saldo a favor, la cubre con fecha de hoy
        if (loan.acceptsPayments() || "PAID".equals(loan.getStatus())) {
            BigDecimal beforeCover = counted();
            ordered().stream()
                    .filter(i -> !i.getDueDate().isAfter(on))
                    .forEach(i -> fromAdvance(i, Allocation.ADVANCE, on));
            loan.credit(counted().subtract(beforeCover));
        }
        settle(on);
    }

    /** Perdona mora, de la cuota más antigua a la más reciente. No mueve dinero. */
    public void waiveMoratory(BigDecimal amount, Long adjustmentId, LocalDate on) {
        if (amount.compareTo(moratoryDue(on)) > 0) {
            throw new IllegalStateException("No hay tanta mora por condonar");
        }
        BigDecimal remaining = amount;
        for (AmortizationSchedule installment : ordered()) {
            BigDecimal part = remaining.min(MoratoryInterest.due(installment, history, terms, on));
            if (part.signum() > 0) {
                add(Kind.WAIVER, null, adjustmentId, Concept.MORATORY, null, installment.getInstallmentNumber(),
                        part, on);
                remaining = remaining.subtract(part);
            }
        }
        settle(on);
    }

    /** Devuelve saldo a favor que no se usó. */
    public void returnAdvance(BigDecimal amount, Long adjustmentId, LocalDate on) {
        if (amount.compareTo(loan.getAdvanceAmount()) > 0) {
            throw new IllegalStateException("No hay saldo a favor suficiente");
        }
        BigDecimal before = counted();
        BigDecimal remaining = amount;
        for (var entry : unusedByPayment().entrySet()) {
            BigDecimal part = remaining.min(entry.getValue());
            if (part.signum() > 0) {
                add(Kind.REFUND, entry.getKey(), adjustmentId, null, null, null, part.negate(), on);
                remaining = remaining.subtract(part);
            }
        }
        if (remaining.signum() > 0) {
            add(Kind.REFUND, null, adjustmentId, null, null, null, remaining.negate(), on);
        }
        loan.setAdvanceAmount(loan.getAdvanceAmount().subtract(amount));
        loan.credit(counted().subtract(before));
        settle(on);
    }

    // ==================== Interno ====================

    private void receiveWithoutSchedule(Long paymentId, BigDecimal amount, LocalDate on) {
        // Sin calendario no se sabe qué es interés y qué es capital: se abona al saldo y no se inventan cuotas
        BigDecimal applied = amount.min(loan.getOutstandingBalance().max(ZERO));
        if (applied.signum() > 0) {
            add(Kind.APPLICATION, paymentId, null, Concept.BALANCE, null, null, applied, on);
            loan.credit(applied);
        }
        loan.setAdvanceAmount(loan.getAdvanceAmount().add(amount.subtract(applied)));
        settle(on);
    }

    private BigDecimal toInstallment(AmortizationSchedule installment, Long paymentId, BigDecimal amount,
                                     Allocation allocation, LocalDate on) {
        if (amount.signum() <= 0) {
            return ZERO;
        }
        BigDecimal paidBefore = installment.getPaidAmount();
        InstallmentAllocator.apply(List.of(installment), amount, on);
        split(installment, paymentId, null, Kind.APPLICATION, allocation, paidBefore, on);
        return amount;
    }

    /** Anota cuánto del cambio en lo pagado fue interés y cuánto capital (el interés se cubre primero). */
    private void split(AmortizationSchedule installment, Long paymentId, Long adjustmentId, Kind kind,
                       Allocation allocation, BigDecimal paidBefore, LocalDate on) {
        BigDecimal paidNow = installment.getPaidAmount();
        BigDecimal interest = paidNow.min(installment.getInterestAmount())
                .subtract(paidBefore.min(installment.getInterestAmount()));
        BigDecimal principal = paidNow.subtract(paidBefore).subtract(interest);
        int number = installment.getInstallmentNumber();
        if (interest.signum() != 0) {
            add(kind, paymentId, adjustmentId, Concept.INTEREST, allocation, number, interest, on);
        }
        if (principal.signum() != 0) {
            add(kind, paymentId, adjustmentId, Concept.PRINCIPAL, allocation, number, principal, on);
        }
    }

    private BigDecimal toMoratory(AmortizationSchedule installment, Long paymentId, BigDecimal available,
                                  LocalDate on) {
        if (available.signum() <= 0) {
            return ZERO;
        }
        MoratoryInterest.Accrual accrual = MoratoryInterest.accrued(installment, history, terms, on);
        BigDecimal due = accrual.total()
                .subtract(MoratoryInterest.paid(installment.getInstallmentNumber(), history)).max(ZERO);
        BigDecimal amount = available.min(due);
        if (amount.signum() > 0) {
            add(Kind.APPLICATION, paymentId, null, Concept.MORATORY, Allocation.DUE,
                    installment.getInstallmentNumber(), amount, on);
            charges.add(new Charge(paymentId, accrual, amount));
        }
        return amount;
    }

    /** Aplica saldo a favor, tomando primero el dinero más antiguo. */
    private void fromAdvance(AmortizationSchedule installment, Allocation allocation, LocalDate on) {
        BigDecimal amount = loan.getAdvanceAmount().min(pending(installment));
        if (amount.signum() <= 0) {
            return;
        }
        loan.setAdvanceAmount(loan.getAdvanceAmount().subtract(amount));
        for (var entry : unusedByPayment().entrySet()) {
            BigDecimal part = amount.min(entry.getValue());
            if (part.signum() > 0) {
                LocalDate received = receivedOn(entry.getKey());
                toInstallment(installment, entry.getKey(), part, allocation, received.isAfter(on) ? received : on);
                amount = amount.subtract(part);
            }
        }
        toInstallment(installment, null, amount, allocation, on);
    }

    /** Deshace lo que aplicó un pago, en orden inverso al de aplicación: capital, mora e interés. */
    private BigDecimal reverseOwn(Long paymentId, BigDecimal amount, Long adjustmentId, LocalDate on) {
        BigDecimal remaining = amount;
        for (AmortizationSchedule installment : newestFirst(ordered())) {
            for (Concept concept : List.of(Concept.PRINCIPAL, Concept.MORATORY, Concept.INTEREST)) {
                BigDecimal part = remaining.min(net(paymentId, concept, installment));
                if (concept != Concept.MORATORY) {
                    part = part.min(installment.getPaidAmount()); // no se quita lo que la cuota ya no tiene
                }
                if (part.signum() <= 0) {
                    continue;
                }
                if (concept != Concept.MORATORY) {
                    InstallmentAllocator.revert(List.of(installment), part);
                }
                add(Kind.REVERSAL, paymentId, adjustmentId, concept, null, installment.getInstallmentNumber(),
                        part.negate(), on);
                remaining = remaining.subtract(part);
            }
            interestFirst(installment, adjustmentId, on);
        }
        return amount.subtract(remaining);
    }

    /**
     * Libera, de la cuota más reciente a la más antigua, dinero que no es de ningún pago con historial: no se sabe
     * qué cuota cubrió cada pago anterior, pero lo que aplicaron los pagos con historial no se toca.
     */
    private BigDecimal releaseUntracked(Long paymentId, BigDecimal amount, Long adjustmentId, LocalDate on) {
        Set<Long> tracked = trackedPayments();
        BigDecimal remaining = amount;
        for (AmortizationSchedule installment : newestFirst(ordered())) {
            BigDecimal ofTracked = history.stream()
                    .filter(m -> Objects.equals(installment.getInstallmentNumber(), m.installment())
                            && (m.concept() == Concept.INTEREST || m.concept() == Concept.PRINCIPAL)
                            && tracked.contains(m.paymentId()))
                    .map(Movement::amount)
                    .reduce(ZERO, BigDecimal::add)
                    .max(ZERO);
            BigDecimal part = remaining.min(installment.getPaidAmount().subtract(ofTracked));
            if (part.signum() <= 0) {
                continue;
            }
            BigDecimal paidBefore = installment.getPaidAmount();
            InstallmentAllocator.revert(List.of(installment), part);
            split(installment, paymentId, adjustmentId, Kind.REVERSAL, null, paidBefore, on);
            remaining = remaining.subtract(part);
        }
        return amount.subtract(remaining);
    }

    private Set<Long> trackedPayments() {
        return history.stream()
                .filter(m -> m.kind() == Kind.RECEIPT)
                .map(Movement::paymentId)
                .collect(Collectors.toSet());
    }

    /** Lo que los pagos con historial abonaron al saldo sin desglose. */
    private BigDecimal trackedBalance() {
        Set<Long> tracked = trackedPayments();
        return history.stream()
                .filter(m -> m.concept() == Concept.BALANCE && tracked.contains(m.paymentId()))
                .map(Movement::amount)
                .reduce(ZERO, BigDecimal::add);
    }

    /**
     * Tras un reverso, lo cubierto de una cuota vuelve a ser interés primero y capital después: se reacomoda en
     * el sentido que haga falta, sin cambiar cuánto está pagado.
     */
    private void interestFirst(AmortizationSchedule installment, Long adjustmentId, LocalDate on) {
        int number = installment.getInstallmentNumber();
        BigDecimal missing = installment.getPaidAmount().min(installment.getInterestAmount())
                .subtract(history.stream()
                        .filter(m -> m.concept() == Concept.INTEREST && m.installment() == number)
                        .map(Movement::amount)
                        .reduce(ZERO, BigDecimal::add));
        if (missing.signum() > 0) {
            reclassify(installment, Concept.PRINCIPAL, Concept.INTEREST, missing, adjustmentId, on);
        } else if (missing.signum() < 0) {
            reclassify(installment, Concept.INTEREST, Concept.PRINCIPAL, missing.negate(), adjustmentId, on);
        }
    }

    private void reclassify(AmortizationSchedule installment, Concept from, Concept to, BigDecimal amount,
                            Long adjustmentId, LocalDate on) {
        int number = installment.getInstallmentNumber();
        BigDecimal remaining = amount;
        List<Long> payers = history.stream()
                .filter(m -> m.concept() == from && m.installment() == number)
                .map(Movement::paymentId)
                .distinct()
                .toList();
        for (Long payer : newestFirst(payers)) {
            BigDecimal part = remaining.min(net(payer, from, installment));
            if (part.signum() > 0) {
                add(Kind.REVERSAL, payer, adjustmentId, from, null, number, part.negate(), on);
                add(Kind.APPLICATION, payer, adjustmentId, to, Allocation.DUE, number, part, on);
                remaining = remaining.subtract(part);
            }
        }
    }

    private BigDecimal net(Long paymentId, Concept concept, AmortizationSchedule installment) {
        return history.stream()
                .filter(m -> Objects.equals(paymentId, m.paymentId()) && m.concept() == concept
                        && m.installment() == installment.getInstallmentNumber())
                .map(Movement::amount)
                .reduce(ZERO, BigDecimal::add);
    }

    private void settle(LocalDate on) {
        if (!loan.acceptsPayments() && !"PAID".equals(loan.getStatus())) {
            return; // refinanciado o cancelado: su estado y fechas ya no se mueven
        }
        boolean noSchedule = loan.getSchedule().isEmpty();
        boolean settled = noSchedule
                ? loan.getOutstandingBalance().signum() <= 0
                : scheduledPending().signum() == 0 && moratoryDue(on).signum() == 0;
        if (settled && loan.acceptsPayments()) {
            loan.setStatus("PAID");
        } else if (!settled && "PAID".equals(loan.getStatus())) {
            loan.setStatus("ACTIVE");
        }
        if (noSchedule) {
            // La fecha de cobro de un préstamo sin calendario no se toca: solo desaparece al liquidarlo
            if (settled) {
                loan.setNextPaymentDate(null);
            }
            return;
        }
        loan.setNextPaymentDate(ordered().stream()
                .filter(i -> pending(i).signum() > 0 || MoratoryInterest.due(i, history, terms, on).signum() > 0)
                .map(AmortizationSchedule::getDueDate)
                .findFirst().orElse(null));
    }

    private BigDecimal applied(Long paymentId, Concept concept) {
        return history.stream()
                .filter(m -> paymentId.equals(m.paymentId()) && m.concept() == concept)
                .map(Movement::amount)
                .reduce(ZERO, BigDecimal::add);
    }

    private LocalDate receivedOn(Long paymentId) {
        return history.stream()
                .filter(m -> m.kind() == Kind.RECEIPT && paymentId.equals(m.paymentId()))
                .map(Movement::date)
                .findFirst().orElse(today);
    }

    private List<AmortizationSchedule> ordered() {
        return loan.getSchedule().stream()
                .sorted(Comparator.comparingInt(AmortizationSchedule::getInstallmentNumber))
                .toList();
    }

    private static <T> List<T> newestFirst(List<T> list) {
        List<T> copy = new ArrayList<>(list);
        Collections.reverse(copy);
        return copy;
    }

    private static BigDecimal pending(AmortizationSchedule installment) {
        return installment.getTotalAmount().subtract(installment.getPaidAmount()).max(ZERO);
    }

    private BigDecimal scheduledPending() {
        return loan.getSchedule().stream().map(LoanLedger::pending).reduce(ZERO, BigDecimal::add);
    }

    /** Saldo a favor que ya cuenta contra el saldo (no puede contar más de lo que falta por cubrir). */
    private BigDecimal countedAdvance() {
        boolean counts = loan.acceptsPayments() || "PAID".equals(loan.getStatus());
        return counts ? loan.getAdvanceAmount().min(scheduledPending()) : ZERO;
    }

    /** Lo que cuenta como pagado en el calendario: cuotas cubiertas más saldo a favor. */
    private BigDecimal counted() {
        return loan.getSchedule().stream().map(AmortizationSchedule::getPaidAmount).reduce(ZERO, BigDecimal::add)
                .add(countedAdvance());
    }

    private void add(Kind kind, Long paymentId, Long adjustmentId, Concept concept, Allocation allocation,
                     Integer installment, BigDecimal amount, LocalDate on) {
        Movement movement = new Movement(null, loan.getId(), paymentId, adjustmentId, kind, concept, allocation,
                installment, amount, on, actor);
        history.add(movement);
        added.add(movement);
    }
}
