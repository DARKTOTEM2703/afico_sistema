package com.afico.infrastructure.service;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.domain.service.CollectionPriority;
import com.afico.domain.service.CollectionPriority.Priority;
import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository.LastPayment;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentScheduleRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentScheduleRepository.AmountDue;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** A quién visitar hoy, en qué orden y cuánto cobrarle: cuotas vencidas más la que vence hoy. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollectionRouteService {

    private final LoanRepository loans;
    private final PaymentScheduleRepository schedules;
    private final PaymentRepository payments;
    private final LoanFinanceService finance;
    private final BusinessCalendar calendar;
    private final DelinquencyRanges ranges;

    /** @param collectorId limita la ruta a la cartera de un cobrador; null devuelve la de toda la cartera */
    public List<RouteStop> today(UUID collectorId) {
        LocalDate today = calendar.today();
        DelinquencyPolicy.Ranges levels = ranges.current();
        List<Loan> due = loans.findDueUntil(today).stream()
                .filter(l -> collectorId == null
                        || l.getCollector() != null && collectorId.equals(l.getCollector().getId()))
                .toList();
        if (due.isEmpty()) {
            return List.of();
        }
        List<Long> ids = due.stream().map(Loan::getId).toList();
        Map<Long, AmountDue> amounts = schedules.amountsDue(ids, today).stream()
                .collect(Collectors.toMap(AmountDue::getLoanId, Function.identity()));
        Map<Long, LocalDate> lastPayments = payments.lastPayments(ids).stream()
                .collect(Collectors.toMap(LastPayment::getLoanId, p -> p.getPaidAt().toLocalDate()));
        Map<Long, LoanFinanceService.Summary> summaries = finance.summaries(due);
        return due.stream()
                .filter(l -> summaries.get(l.getId()).totalDue().signum() > 0)
                .map(l -> stop(l, amounts.get(l.getId()), lastPayments.get(l.getId()), summaries.get(l.getId()), today,
                        levels))
                .sorted(Comparator.comparingInt(RouteStop::priority).thenComparing(RouteStop::amountDue).reversed())
                .toList();
    }

    /**
     * @param due null si no hay capital vencido (solo mora) o el préstamo no tiene cronograma: se cobra una cuota,
     *            o todo el saldo si ya pasó su vencimiento final
     */
    private static RouteStop stop(Loan loan, AmountDue due, LocalDate lastPayment, LoanFinanceService.Summary money,
                                  LocalDate today, DelinquencyPolicy.Ranges levels) {
        var client = loan.getClient();
        int days = DelinquencyPolicy.daysOverdue(loan.getStatus(), loan.getNextPaymentDate(), loan.getDueDate(),
                loan.getBalance(), today);
        boolean matured = !money.scheduled() && loan.getDueDate().isBefore(today);
        BigDecimal installments = due != null ? due.getAmount()
                : money.scheduled() ? BigDecimal.ZERO
                : matured ? loan.getBalance() : loan.getPaymentAmount();
        BigDecimal amountDue = installments.add(money.moratoryDue());
        Priority priority = CollectionPriority.of(days, due == null ? 1 : due.getInstallments(),
                lastPayment == null ? null
                        : Math.toIntExact(Math.max(0, ChronoUnit.DAYS.between(lastPayment, today))), levels);
        if (days == 0 && !"ACTIVE".equals(loan.getStatus())) {
            priority = new Priority(1, List.of("Marcado como vencido, sin fecha para contar los días"));
        }
        return new RouteStop(loan.getId().toString(), loan.getLoanCode(), client.getId().toString(),
                client.getFullName(), client.getPhone(), client.getAddress(), client.getLatitude(), client.getLongitude(),
                loan.getCollector() == null ? null : loan.getCollector().getFullName(),
                amountDue.min(money.totalDue()), money.totalDue(), days,
                DelinquencyPolicy.levelFor(loan.getStatus(), days, levels),
                priority.score(), priority.reasons());
    }

    public record RouteStop(String loanId, String loanCode, String clientId, String clientName, String phone,
                            String address, BigDecimal latitude, BigDecimal longitude, String collectorName,
                            BigDecimal amountDue, BigDecimal balance, int daysOverdue, String paymentStatus,
                            int priority, List<String> reasons) {
    }
}
