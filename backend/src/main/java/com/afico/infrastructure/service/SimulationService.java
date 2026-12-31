package com.afico.infrastructure.service;

import com.afico.application.dto.LoanConditions;
import com.afico.application.port.out.BusinessCalendar;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.service.DelinquencyPolicy;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.service.LoanService;
import com.afico.domain.service.MoratoryInterest;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.adapter.out.persistence.entity.PaymentSchedule;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Compara ofertas de préstamo bajo escenarios que define quien consulta. No guarda nada y todo resultado es una
 * ESTIMACIÓN. No hay supuestos por omisión sobre tasas, morosidad ni costos.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SimulationService {

    public record Offer(LoanConditions conditions, LocalDate startDate) {
    }

    /**
     * @param uncollectedPercent % del total que se supone que no se cobra
     * @param operatingCost      costo de operar este préstamo
     * @param delayDays          días de atraso supuestos en cada cuota (para estimar mora)
     */
    public record Scenario(String name, BigDecimal uncollectedPercent, BigDecimal operatingCost, int delayDays) {
    }

    public record Outcome(String scenario, BigDecimal expectedCollected, BigDecimal expectedLoss,
                          BigDecimal moratoryIncome, BigDecimal operatingCost, BigDecimal estimatedResult) {
    }

    public record Installment(int number, LocalDate dueDate, BigDecimal principal, BigDecimal interest) {
    }

    public record Result(Offer offer, BigDecimal installmentAmount, BigDecimal totalInterest, BigDecimal totalPayable,
                         LocalDate lastDueDate, List<Installment> schedule, List<Outcome> scenarios) {
    }

    /** Hechos del cliente para decidir; no es una calificación. */
    public record ClientHistory(int loans, int paidOff, int open, BigDecimal openBalance, int overdueInstallments,
                                long maxDaysOverdue) {
    }

    public record Simulation(String nature, List<Result> offers, ClientHistory client, List<String> assumptions) {
    }

    private final LoanService loanService;
    private final LoanRepository loans;
    private final PaymentScheduleRepository schedules;
    private final BusinessCalendar calendar;

    public Simulation simulate(List<Offer> offers, List<Scenario> scenarios, MoratoryTerms moratory, Long clientId) {
        List<Result> results = offers.stream().map(offer -> simulate(offer, scenarios, moratory)).toList();
        return new Simulation("ESTIMACION", results, clientId == null ? null : history(clientId), List.of(
                "Cada oferta usa el método indicado: cuota fija sobre saldos (tasa anual) o cargo fijo sobre el "
                        + "capital por todo el plazo",
                "La parte no cobrada se descuenta del total a cobrar; no se modela recuperación posterior",
                moratory.charges() ? "La mora supone que todas las cuotas se atrasan los días indicados"
                        : "Sin condiciones de mora completas no se estima ingreso por mora",
                "No incluye impuestos, IVA ni costo del dinero prestado"));
    }

    private Result simulate(Offer offer, List<Scenario> scenarios, MoratoryTerms moratory) {
        LoanConditions c = offer.conditions();
        var loan = new com.afico.domain.model.Loan(0L, c.principal(), c.interestRate(), c.frequency(),
                c.installments(), offer.startDate(), c.method());
        List<AmortizationSchedule> schedule = loanService.generateAmortizationSchedule(loan);
        BigDecimal total = loan.getTotalPayableAmount();
        List<Outcome> outcomes = scenarios.stream().map(s -> {
            BigDecimal share = BigDecimal.valueOf(100).subtract(s.uncollectedPercent());
            BigDecimal collected = percent(total, share);
            BigDecimal late = percent(moratoryIncome(schedule, moratory, s.delayDays()), share);
            return new Outcome(s.name(), collected, total.subtract(collected), late, s.operatingCost(),
                    collected.add(late).subtract(c.principal()).subtract(s.operatingCost()));
        }).toList();
        return new Result(offer, loan.getInstallmentAmount(), loan.getTotalInterest(), total, loan.getEndDate(),
                schedule.stream().map(i -> new Installment(i.getInstallmentNumber(), i.getDueDate(),
                        i.getPrincipalAmount(), i.getInterestAmount())).toList(),
                outcomes);
    }

    private static BigDecimal moratoryIncome(List<AmortizationSchedule> schedule, MoratoryTerms terms, int delayDays) {
        if (!terms.charges() || delayDays <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        MoratoryTerms always = new MoratoryTerms(null, terms.rate(), terms.ratePeriod(), terms.dayBasis(),
                terms.rounding(), LocalDate.of(1970, 1, 1), terms.contractReference());
        return schedule.stream().map(i -> {
            i.setPaidAmount(BigDecimal.ZERO.setScale(2));
            return MoratoryInterest.accrued(i, List.of(), always, i.getDueDate().plusDays(delayDays)).total();
        }).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static BigDecimal percent(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private ClientHistory history(Long clientId) {
        LocalDate today = calendar.today();
        List<Loan> own = loans.findByClientIdOrderByCreatedAtDesc(clientId);
        List<Loan> open = own.stream()
                .filter(l -> DelinquencyPolicy.COLLECTABLE.contains(l.getStatus()))
                .toList();
        List<PaymentSchedule> overdue = open.isEmpty() ? List.of()
                : schedules.findByLoanIdInOrderByPaymentNumberAsc(open.stream().map(Loan::getId).toList()).stream()
                .filter(s -> !"PAID".equals(s.getStatus()) && s.getDueDate().isBefore(today))
                .toList();
        return new ClientHistory(own.size(), (int) own.stream().filter(l -> "PAID".equals(l.getStatus())).count(),
                open.size(), open.stream().map(Loan::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add),
                overdue.size(),
                overdue.stream().mapToLong(s -> ChronoUnit.DAYS.between(s.getDueDate(), today)).max().orElse(0));
    }
}
