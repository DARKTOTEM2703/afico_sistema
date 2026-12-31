package com.afico.infrastructure.service;

import com.afico.application.port.out.LedgerPort;
import com.afico.application.port.out.SavePaymentPort;
import com.afico.application.usecase.LoanAccounts;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.MoratoryTimeline;
import com.afico.domain.model.Movement;
import com.afico.domain.model.Payment;
import com.afico.domain.service.Amortization;
import com.afico.domain.service.DelinquencyPolicy;
import com.afico.domain.service.LoanLedger;
import com.afico.domain.service.MoratoryInterest;
import com.afico.infrastructure.adapter.out.persistence.AmortizationSchedulePersistenceAdapter;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.adapter.out.persistence.entity.PaymentSchedule;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentScheduleRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Lo que la oficina, el cobrador y el cliente ven del dinero de un préstamo. */
@Slf4j
@Service
@Transactional(readOnly = true)
public class LoanFinanceService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final Long PREVIEW = -1L;

    /** @param review true si no se puede determinar la mora de este préstamo vigente */
    public record Summary(BigDecimal credit, BigDecimal moratoryDue, BigDecimal totalDue, boolean review,
                          boolean scheduled) {
    }

    /** Las condiciones que rigen hoy. @param effectiveFrom null: desde siempre */
    public record Terms(BigDecimal rate, String ratePeriod, Integer dayBasis, String rounding, LocalDate accrualStart,
                        String contractReference, LocalDate effectiveFrom, List<String> missing) {
    }

    /** Cómo se calculó la mora de una cuota a la fecha de hoy. */
    public record MoratoryLine(int installment, LocalDate from, LocalDate to, int days, BigDecimal principal,
                               BigDecimal amount) {
    }

    public record Consent(String reference, LocalDateTime recordedAt) {
    }

    public record Finance(BigDecimal balance, BigDecimal credit, BigDecimal creditToReturn, BigDecimal moratoryDue,
                          BigDecimal totalDue, List<String> reviewReasons, Terms terms,
                          List<MoratoryLine> moratoryLines, Consent consent, String legalFigure,
                          MoratoryTermsService.Change pendingTerms) {
    }

    public record InstallmentShare(int number, LocalDate dueDate, BigDecimal interest, BigDecimal moratory,
                                   BigDecimal principal, boolean fullyPaid) {
    }

    /**
     * A dónde fue cada peso de un pago. received = toInterest + toMoratory + toPrincipal + toBalance + toCredit
     * + refunded (en pagos con desglose).
     */
    public record Breakdown(Long paymentId, String paymentCode, String status, BigDecimal received,
                            BigDecimal toInterest, BigDecimal toMoratory, BigDecimal toPrincipal,
                            BigDecimal toBalance, BigDecimal toCredit, BigDecimal refunded,
                            List<InstallmentShare> installments, List<Integer> pendingInstallments,
                            BigDecimal balance, BigDecimal totalDue, List<LedgerPort.ChargeLine> moratoryCalculations,
                            List<String> notes, Ahead ahead) {

        Breakdown with(Ahead warning) {
            return new Breakdown(paymentId, paymentCode, status, received, toInterest, toMoratory, toPrincipal,
                    toBalance, toCredit, refunded, installments, pendingInstallments, balance, totalDue,
                    moratoryCalculations, notes, warning);
        }
    }

    /**
     * El cobro que se está revisando pagaría interés que todavía no se genera.
     *
     * @param interest      ese interés
     * @param payoffAmount  lo que costaría dejar el préstamo en cero con "Liquidar hoy"
     * @param payoffSavings cuánto se ahorra frente a pagar todo como un cobro normal
     */
    public record Ahead(BigDecimal interest, BigDecimal payoffAmount, BigDecimal payoffSavings) {
    }

    public record Difference(String concept, BigDecimal recorded, BigDecimal expected) {
    }

    public record Reconciliation(boolean matches, BigDecimal recordedPaid, BigDecimal moneyReceived,
                                 List<Difference> differences, List<String> pending) {
    }

    /** Una cuota vencida y lo que se le debe. */
    public record Overdue(int number, LocalDate dueDate, int days, BigDecimal principal, BigDecimal interest,
                          BigDecimal moratory, BigDecimal total) {
    }

    /**
     * De dónde sale cada importe de un préstamo. Los campos en null no se pueden determinar con los datos que hay
     * (préstamo sin calendario o sin separar capital e interés): se muestran como pendientes de revisión.
     *
     * @param totalInterest interés ordinario registrado al otorgarlo
     * @param paidOutside   pagado que no está en ninguna cuota: saldo a favor ya descontado o abonos al saldo
     * @param overdueTotal  capital vencido + interés ordinario pendiente vencido + interés moratorio
     */
    public record Statement(LocalDate asOf, String interestMethod, String methodExplanation, BigDecimal principal,
                            BigDecimal interestRate, String frequency, int installments, Integer termMonths,
                            BigDecimal installmentAmount, BigDecimal totalInterest, BigDecimal totalPayable,
                            BigDecimal paid, BigDecimal balance, BigDecimal credit, boolean scheduled,
                            BigDecimal principalPaid, BigDecimal interestPaid, BigDecimal paidOutside,
                            BigDecimal interestOverdue, BigDecimal interestUpcoming, BigDecimal moratoryPaid,
                            BigDecimal moratoryWaived, BigDecimal moratoryDue, String level, int daysOverdue,
                            List<Overdue> overdueInstallments, BigDecimal overduePrincipal, BigDecimal overdueTotal,
                            BigDecimal dueToday, BigDecimal totalDue, List<String> reviewReasons,
                            BigDecimal interestNotCharged, List<LedgerPort.Settlement> settlements) {
    }

    private final LoanAccounts accounts;
    private final LedgerPort ledgers;
    private final SavePaymentPort payments;
    private final LoanRepository loans;
    private final PaymentScheduleRepository schedules;
    private final PaymentIdempotencyService idempotency;
    private final MoratoryTermsService moratoryTerms;
    private final Clock clock;
    private final String legalFigure;

    public LoanFinanceService(LoanAccounts accounts, LedgerPort ledgers, SavePaymentPort payments,
                              LoanRepository loans, PaymentScheduleRepository schedules,
                              PaymentIdempotencyService idempotency, MoratoryTermsService moratoryTerms,
                              Clock clock,
                              @Value("${afico.legal.figure:PENDIENTE}") String legalFigure) {
        this.accounts = accounts;
        this.ledgers = ledgers;
        this.payments = payments;
        this.loans = loans;
        this.schedules = schedules;
        this.idempotency = idempotency;
        this.moratoryTerms = moratoryTerms;
        this.clock = clock;
        this.legalFigure = legalFigure;
    }

    // ==================== Cartera ====================

    public Map<Long, Summary> summaries(Collection<Loan> list) {
        List<Long> ids = list.stream().map(Loan::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<PaymentSchedule>> installments = schedules.findByLoanIdInOrderByPaymentNumberAsc(ids).stream()
                .collect(Collectors.groupingBy(PaymentSchedule::getLoanId));
        Map<Long, List<Movement>> movements = ledgers.movements(ids);
        Map<Long, MoratoryTimeline> terms = ledgers.terms(ids);
        return list.stream().collect(Collectors.toMap(Loan::getId, loan -> summary(loan,
                installments.getOrDefault(loan.getId(), List.of()), movements.getOrDefault(loan.getId(), List.of()),
                terms.getOrDefault(loan.getId(), MoratoryTimeline.NONE))));
    }

    public Summary summary(Loan loan) {
        return summaries(List.of(loan)).get(loan.getId());
    }

    private Summary summary(Loan entity, List<PaymentSchedule> rows, List<Movement> movements,
                            MoratoryTimeline terms) {
        com.afico.domain.model.Loan loan = new com.afico.domain.model.Loan();
        loan.setId(entity.getId());
        loan.setStatus(entity.getStatus());
        loan.setOutstandingBalance(entity.getBalance());
        loan.setTotalPaid(entity.getPaidAmount());
        loan.setAdvanceAmount(entity.getAdvanceAmount());
        loan.setSchedule(rows.stream().map(AmortizationSchedulePersistenceAdapter::toDomain).toList());
        LocalDate today = accounts.today();
        LoanLedger ledger = new LoanLedger(loan, movements, terms, null, today);
        BigDecimal moratory = ledger.moratoryDue(today);
        return new Summary(entity.getAdvanceAmount(), moratory, entity.getBalance().add(moratory),
                loan.acceptsPayments() && !reviewReasons(loan.getSchedule(), ledger.terms()).isEmpty(),
                !rows.isEmpty());
    }

    private static List<String> reviewReasons(List<AmortizationSchedule> schedule, MoratoryTerms terms) {
        List<String> reasons = new ArrayList<>();
        if (schedule.isEmpty()) {
            reasons.add("El préstamo no tiene calendario de cuotas");
        } else if (schedule.stream().anyMatch(AmortizationSchedule::isBreakdownMissing)) {
            reasons.add("Hay cuotas sin separar capital e interés");
        }
        if (!terms.complete()) {
            reasons.add("Falta del contrato: " + String.join(", ", terms.missing()));
        }
        return reasons;
    }

    // ==================== Detalle de un préstamo ====================

    /** Mora por cobrar hoy de cada cuota. */
    public Map<Integer, BigDecimal> moratoryByInstallment(Long loanId) {
        LoanLedger ledger = accounts.read(loanId);
        if (!ledger.loan().acceptsPayments()) {
            return Map.of();
        }
        return ledger.loan().getSchedule().stream().collect(Collectors.toMap(
                AmortizationSchedule::getInstallmentNumber,
                i -> MoratoryInterest.due(i, ledger.movements(), ledger.timeline(), accounts.today())));
    }

    /** Cuánto costaría liquidar hoy. No guarda nada. */
    public LoanLedger.Payoff payoff(Long loanId) {
        accounts.requireNoOpenRefunds(loanId);
        return accounts.read(loanId).payoffQuote(accounts.today());
    }

    /** @param viewer usuario de oficina que consulta; null para no incluir los cambios de mora pendientes */
    public Finance finance(Long loanId, UUID viewer) {
        Loan entity = entity(loanId);
        LoanLedger ledger = accounts.read(loanId);
        ledger.applyDueAdvance(accounts.today());
        com.afico.domain.model.Loan loan = ledger.loan();
        MoratoryTerms terms = ledger.terms();
        BigDecimal moratory = ledger.moratoryDue(accounts.today());
        List<MoratoryLine> lines = !loan.acceptsPayments() ? List.of() : loan.getSchedule().stream()
                .filter(i -> MoratoryInterest.due(i, ledger.movements(), ledger.timeline(), accounts.today()).signum() > 0)
                .flatMap(i -> MoratoryInterest.accrued(i, ledger.movements(), ledger.timeline(), accounts.today()).segments()
                        .stream().map(s -> new MoratoryLine(i.getInstallmentNumber(), s.from(), s.to(), s.days(),
                                s.principal(), s.amount())))
                .toList();
        Consent consent = entity.getAdvanceConsentReference() == null ? null
                : new Consent(entity.getAdvanceConsentReference(), entity.getAdvanceConsentRecordedAt());
        return new Finance(loan.getOutstandingBalance(), loan.getAdvanceAmount(), ledger.surplus(), moratory,
                loan.getOutstandingBalance().add(moratory),
                loan.acceptsPayments() ? reviewReasons(loan.getSchedule(), terms) : List.of(),
                new Terms(terms.rate(), name(terms.ratePeriod()), terms.dayBasis(), name(terms.rounding()),
                        terms.accrualStart(), terms.contractReference(), terms.effectiveFrom(), terms.missing()),
                lines, consent, legalFigure,
                viewer == null ? null : moratoryTerms.pending(loanId, viewer));
    }

    /** Solo guarda la evidencia: no cambia cómo se aplica el dinero. */
    @Transactional
    public void recordConsent(Long loanId, String reference, UUID user) {
        if (reference == null || reference.isBlank()) {
            throw new BusinessRuleException("Capture la referencia del documento firmado");
        }
        accounts.lock(loanId, user);
        Loan entity = entity(loanId);
        if (entity.getAdvanceConsentReference() != null) {
            throw new BusinessRuleException("Ya hay una autorización registrada para este préstamo");
        }
        entity.setAdvanceConsentReference(reference.trim());
        entity.setAdvanceConsentRecordedBy(user);
        entity.setAdvanceConsentRecordedAt(LocalDateTime.now(clock));
        loans.save(entity);
    }

    /** Explicación en palabras del método con que se calculó el interés ordinario. */
    public static String explain(Amortization.Method method, BigDecimal principal, BigDecimal rate,
                                 String frequency, BigDecimal totalInterest) {
        if (method == Amortization.Method.AMORTIZED) {
            int periods = Amortization.periodsPerYear(frequency);
            BigDecimal perPeriod = rate.divide(BigDecimal.valueOf(periods), 4, RoundingMode.HALF_UP)
                    .stripTrailingZeros();
            return "Cuota fija sobre saldos: en cada pago se cobra " + perPeriod.toPlainString() + "% ("
                    + rate.stripTrailingZeros().toPlainString() + "% anual entre " + periods
                    + " periodos) sobre el capital que aún se debe; el resto de la cuota abona a capital.";
        }
        BigDecimal formula = principal.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        if (formula.compareTo(totalInterest) != 0) {
            return "Cargo fijo: se registró un interés total de $" + totalInterest.toPlainString() + " al otorgarlo.";
        }
        return "Cargo fijo sobre el capital: " + rate.stripTrailingZeros().toPlainString() + "% de $"
                + principal.toPlainString() + " = $" + totalInterest.toPlainString()
                + " por todo el plazo. No es una tasa anual y no baja al abonar capital.";
    }

    /** Resumen, intereses y morosidad de un préstamo a la fecha de negocio. No guarda nada. */
    public Statement statement(Long loanId, DelinquencyPolicy.Ranges ranges) {
        Loan entity = entity(loanId);
        LoanLedger ledger = accounts.read(loanId);
        LocalDate today = accounts.today();
        ledger.applyDueAdvance(today);
        com.afico.domain.model.Loan loan = ledger.loan();
        List<AmortizationSchedule> schedule = loan.getSchedule().stream()
                .sorted(Comparator.comparingInt(AmortizationSchedule::getInstallmentNumber))
                .toList();
        boolean collectable = loan.acceptsPayments();
        boolean split = !schedule.isEmpty() && schedule.stream().noneMatch(AmortizationSchedule::isBreakdownMissing);

        BigDecimal schedulePaid = ZERO;
        BigDecimal interestPaid = ZERO;
        BigDecimal interestOverdue = ZERO;
        BigDecimal interestUpcoming = ZERO;
        BigDecimal overduePrincipal = ZERO;
        BigDecimal dueToday = ZERO;
        List<Overdue> overdue = new ArrayList<>();
        for (AmortizationSchedule i : schedule) {
            BigDecimal covered = i.getPaidAmount();
            BigDecimal interestCovered = covered.min(i.getInterestAmount());
            BigDecimal interestPending = i.getInterestAmount().subtract(interestCovered).max(ZERO);
            BigDecimal pending = i.getTotalAmount().subtract(covered).max(ZERO);
            BigDecimal moratory = collectable
                    ? MoratoryInterest.due(i, ledger.movements(), ledger.timeline(), today) : ZERO;
            schedulePaid = schedulePaid.add(covered);
            interestPaid = interestPaid.add(interestCovered);
            boolean past = collectable && i.getDueDate().isBefore(today);
            if (past) {
                interestOverdue = interestOverdue.add(interestPending);
                overduePrincipal = overduePrincipal.add(pending.subtract(interestPending));
            } else {
                interestUpcoming = interestUpcoming.add(interestPending);
                if (collectable && i.getDueDate().isEqual(today)) {
                    dueToday = dueToday.add(pending);
                }
            }
            if (past && pending.add(moratory).signum() > 0) {
                overdue.add(new Overdue(i.getInstallmentNumber(), i.getDueDate(),
                        DelinquencyPolicy.daysOverdue(i.getDueDate(), today), pending.subtract(interestPending),
                        interestPending, moratory, pending.add(moratory)));
            }
        }

        BigDecimal moratoryDue = ledger.moratoryDue(today);
        BigDecimal moratoryPaid = ledger.movements().stream()
                .filter(m -> m.concept() == Movement.Concept.MORATORY && m.kind() != Movement.Kind.WAIVER)
                .map(Movement::amount).reduce(ZERO, BigDecimal::add);
        BigDecimal waived = ledger.movements().stream()
                .filter(m -> m.kind() == Movement.Kind.WAIVER)
                .map(Movement::amount).reduce(ZERO, BigDecimal::add);
        int days = DelinquencyPolicy.daysOverdue(loan.getStatus(), loan.getNextPaymentDate(), entity.getDueDate(),
                loan.getOutstandingBalance(), today);
        Amortization.Method method = loan.getInterestMethod();
        BigDecimal totalInterest = entity.getTotalAmount().subtract(entity.getAmount());
        List<String> review = collectable ? reviewReasons(schedule, ledger.terms()) : List.of();

        return new Statement(today, method.name(),
                explain(method, entity.getAmount(), entity.getInterestRate(), entity.getPaymentFrequency(),
                        totalInterest),
                entity.getAmount(), entity.getInterestRate(), entity.getPaymentFrequency(),
                loan.getNumberOfInstallments(), entity.getTermMonths(), entity.getPaymentAmount(), totalInterest,
                entity.getTotalAmount().subtract(entity.getInterestNotCharged()), loan.getTotalPaid(),
                loan.getOutstandingBalance(), loan.getAdvanceAmount(),
                !schedule.isEmpty(),
                split ? schedulePaid.subtract(interestPaid) : null, split ? interestPaid : null,
                split ? loan.getTotalPaid().subtract(schedulePaid) : null,
                split ? interestOverdue : null, split ? interestUpcoming : null,
                moratoryPaid, waived, moratoryDue,
                DelinquencyPolicy.levelFor(loan.getStatus(), days, ranges), days,
                overdue, split ? overduePrincipal : null,
                split ? overduePrincipal.add(interestOverdue).add(moratoryDue) : null,
                schedule.isEmpty() ? null : dueToday, loan.getOutstandingBalance().add(moratoryDue), review,
                entity.getInterestNotCharged(),
                ledgers.settlements(loanId).stream().filter(x -> x.voidedAt() == null).toList());
    }

    // ==================== Pagos ====================

    public boolean hasPayment(Long loanId, Long paymentId) {
        return payments.findById(paymentId).map(p -> p.getLoanId().equals(loanId)).orElse(false);
    }

    /** Cómo se repartiría un cobro hecho hoy. No guarda nada. */
    public Breakdown preview(Long loanId, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            throw new BusinessRuleException("El importe debe ser mayor a cero y con máximo dos decimales");
        }
        LoanLedger ledger = accounts.read(loanId);
        if (!ledger.loan().acceptsPayments()) {
            throw new BusinessRuleException("El préstamo no admite pagos (estado " + ledger.loan().getStatus() + ")");
        }
        LocalDate today = accounts.today();
        ledger.applyDueAdvance(today);
        if (amount.compareTo(ledger.totalDue(today)) > 0) {
            throw new BusinessRuleException("El monto excede el saldo pendiente de $" + ledger.totalDue(today));
        }
        LoanLedger.Payoff payoff = ledger.supportsPayoff() ? ledger.payoffQuote(today) : null;
        BigDecimal aheadBefore = ledger.interestCoveredAhead(today);
        ledger.receive(PREVIEW, amount.setScale(2), today);
        BigDecimal ahead = ledger.interestCoveredAhead(today).subtract(aheadBefore);
        List<LedgerPort.ChargeLine> charges = ledger.charges().stream()
                .flatMap(c -> c.accrual().segments().stream().map(s -> new LedgerPort.ChargeLine(
                        c.accrual().installment(), s.from(), s.to(), s.days(), s.principal(), s.amount(),
                        c.accrual().total(), c.charged(), s.terms().rate(),
                        name(s.terms().ratePeriod()), s.terms().dayBasis(),
                        name(s.terms().rounding()))))
                .toList();
        Breakdown breakdown = breakdown(ledger, PREVIEW, null, "PREVIEW", amount.setScale(2), charges,
                new ArrayList<>());
        return ahead.signum() > 0
                ? breakdown.with(new Ahead(ahead, payoff.amount(), payoff.interestNotCharged()))
                : breakdown;
    }

    public Breakdown detail(Long loanId, Long paymentId) {
        Payment payment = payments.findById(paymentId)
                .filter(p -> p.getLoanId().equals(loanId))
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        LoanLedger ledger = accounts.read(loanId);
        boolean received = Payment.STATUS_COMPLETED.equals(payment.getStatus())
                || Payment.STATUS_REFUNDED.equals(payment.getStatus());
        List<String> notes = new ArrayList<>();
        if (!received) {
            notes.add(Payment.STATUS_PENDING.equals(payment.getStatus())
                    ? "Pago sin confirmar: todavía no cuenta" : "Pago rechazado o cancelado: no cuenta");
        } else if (ledger.movements().stream().noneMatch(m -> m.kind() == Movement.Kind.RECEIPT
                && paymentId.equals(m.paymentId()))) {
            notes.add("Pago registrado antes del desglose: solo se conoce que aplicó $"
                    + (payment.getAppliedAmount() == null ? ZERO : payment.getAppliedAmount()) + " al préstamo");
        }
        return breakdown(ledger, paymentId, payment.getPaymentCode(), payment.getStatus(),
                received ? payment.getAmount() : ZERO, ledgers.charges(paymentId), notes);
    }

    private Breakdown breakdown(LoanLedger ledger, Long paymentId, String code, String status,
                                       BigDecimal received, List<LedgerPort.ChargeLine> charges, List<String> notes) {
        List<Movement> own = ledger.movements().stream()
                .filter(m -> paymentId.equals(m.paymentId()))
                .toList();
        BigDecimal interest = sum(own, Movement.Concept.INTEREST);
        BigDecimal moratory = sum(own, Movement.Concept.MORATORY);
        BigDecimal principal = sum(own, Movement.Concept.PRINCIPAL);
        BigDecimal balance = sum(own, Movement.Concept.BALANCE);
        BigDecimal refunded = ledger.refunded(paymentId);
        boolean tracked = own.stream().anyMatch(m -> m.kind() == Movement.Kind.RECEIPT);
        BigDecimal credit = tracked ? received.subtract(interest).subtract(moratory).subtract(principal)
                .subtract(balance).subtract(refunded) : ZERO;

        Map<Integer, AmortizationSchedule> schedule = ledger.loan().getSchedule().stream()
                .collect(Collectors.toMap(AmortizationSchedule::getInstallmentNumber, Function.identity()));
        List<InstallmentShare> shares = own.stream()
                .map(Movement::installment)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .map(number -> {
                    List<Movement> part = own.stream().filter(m -> number.equals(m.installment())).toList();
                    AmortizationSchedule installment = schedule.get(number);
                    return new InstallmentShare(number, installment.getDueDate(),
                            sum(part, Movement.Concept.INTEREST), sum(part, Movement.Concept.MORATORY),
                            sum(part, Movement.Concept.PRINCIPAL),
                            installment.getPaidAmount().compareTo(installment.getTotalAmount()) >= 0);
                })
                .toList();
        List<Integer> pending = ledger.loan().getSchedule().stream()
                .filter(i -> i.getPaidAmount().compareTo(i.getTotalAmount()) < 0)
                .map(AmortizationSchedule::getInstallmentNumber)
                .sorted()
                .toList();
        LocalDate today = accounts.today();
        if (ledger.loan().getSchedule().isEmpty()) {
            notes.add("El préstamo no tiene calendario de cuotas: el dinero se abona al saldo");
        }
        return new Breakdown(PREVIEW.equals(paymentId) ? null : paymentId, code, status, received, interest, moratory,
                principal, balance, credit, refunded, shares, pending, ledger.loan().getOutstandingBalance(),
                ledger.totalDue(today), charges, notes, null);
    }

    // ==================== Conciliación ====================

    /** Compara lo guardado con el historial y con los pagos registrados. Informa; no corrige. */
    public Reconciliation reconcile(Long loanId) {
        Loan entity = entity(loanId);
        LoanLedger ledger = accounts.read(loanId);
        com.afico.domain.model.Loan loan = ledger.loan();
        List<Movement> movements = ledger.movements();
        List<Difference> differences = new ArrayList<>();

        BigDecimal credit = ledger.unusedByPayment().values().stream().reduce(ZERO, BigDecimal::add)
                .add(movements.stream()
                        .filter(m -> m.kind() == Movement.Kind.REFUND && m.paymentId() == null)
                        .map(Movement::amount).reduce(ZERO, BigDecimal::add));
        BigDecimal scheduledPending = loan.getSchedule().stream()
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount()).max(ZERO))
                .reduce(ZERO, BigDecimal::add);
        boolean counts = loan.acceptsPayments() || "PAID".equals(loan.getStatus());
        BigDecimal rebuiltPaid = sum(movements, Movement.Concept.INTEREST)
                .add(sum(movements, Movement.Concept.PRINCIPAL))
                .add(sum(movements, Movement.Concept.BALANCE))
                .add(counts ? credit.min(scheduledPending) : ZERO);
        differ(differences, "Pagado del préstamo contra el historial", entity.getPaidAmount(), rebuiltPaid);
        differ(differences, "Saldo a favor contra el historial", entity.getAdvanceAmount(), credit);
        differ(differences, "Saldo pendiente contra total menos pagado", entity.getBalance(),
                entity.getTotalAmount().subtract(entity.getInterestNotCharged()).subtract(entity.getPaidAmount()));
        for (AmortizationSchedule installment : loan.getSchedule()) {
            List<Movement> part = movements.stream()
                    .filter(m -> Objects.equals(installment.getInstallmentNumber(), m.installment()))
                    .toList();
            differ(differences, "Cuota " + installment.getInstallmentNumber() + " contra el historial",
                    installment.getPaidAmount(),
                    sum(part, Movement.Concept.INTEREST).add(sum(part, Movement.Concept.PRINCIPAL)));
        }

        BigDecimal money = payments.findByLoanId(loanId).stream()
                .filter(p -> Payment.STATUS_COMPLETED.equals(p.getStatus()))
                .map(p -> p.getAmount().subtract(ledger.refunded(p.getId())))
                .reduce(ZERO, BigDecimal::add);
        // La mora condonada no es dinero recibido
        BigDecimal reflected = entity.getPaidAmount().add(sum(movements.stream()
                        .filter(m -> m.kind() != Movement.Kind.WAIVER).toList(), Movement.Concept.MORATORY))
                .add(ledger.surplus());
        if (reflected.compareTo(money) > 0) {
            differences.add(new Difference("Pagado sin un pago registrado que lo respalde", reflected, money));
        } else if (reflected.compareTo(money) < 0) {
            differences.add(new Difference("Dinero recibido que no se refleja en el préstamo", reflected, money));
        }

        List<String> pending = new ArrayList<>();
        if (idempotency.hasOpenCharge(loanId)) {
            pending.add("Hay un cobro con tarjeta sin confirmar: consúltelo en la pasarela antes de volver a cobrar");
        }
        if (payments.findByLoanId(loanId).stream().anyMatch(p -> Payment.STATUS_PENDING.equals(p.getStatus()))) {
            pending.add("Hay pagos pendientes de confirmación");
        }
        return new Reconciliation(differences.isEmpty(), entity.getPaidAmount(), money, differences, pending);
    }

    private static void differ(List<Difference> differences, String concept, BigDecimal recorded,
                               BigDecimal expected) {
        if (recorded.compareTo(expected) != 0) {
            differences.add(new Difference(concept, recorded, expected));
        }
    }

    /** Neto aplicado de un concepto (aplicaciones, reversos y apertura). */
    private static BigDecimal sum(List<Movement> movements, Movement.Concept concept) {
        return movements.stream()
                .filter(m -> m.concept() == concept)
                .map(Movement::amount)
                .reduce(ZERO, BigDecimal::add);
    }

    private Loan entity(Long loanId) {
        return loans.findById(loanId).orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
