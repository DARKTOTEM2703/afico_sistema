package com.afico.infrastructure.service;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.domain.model.User;
import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository.DailyCollection;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Indicadores de la cartera por cobrar, calculados por la base; solo los atrasados se cargan en memoria. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private static final int TREND_DAYS = 14;
    private static final int LATE_LIST = 10;

    private final LoanRepository loans;
    private final PaymentRepository payments;
    private final UserRepository users;
    private final BusinessCalendar calendar;
    private final DelinquencyRanges ranges;

    public Dashboard current() {
        LocalDate today = calendar.today();
        DelinquencyPolicy.Ranges levels = ranges.current();
        var portfolio = loans.portfolioTotals(today, today.minusDays(levels.recentMaxDays()));
        var collectedToday = payments.collectedBetween(today.atStartOfDay(), today.plusDays(1).atStartOfDay());

        LocalDate from = today.minusDays(TREND_DAYS - 1L);
        Map<LocalDate, BigDecimal> byDay = payments
                .dailyCollection(from.atStartOfDay(), today.plusDays(1).atStartOfDay()).stream()
                .collect(Collectors.toMap(DailyCollection::getDay, DailyCollection::getTotal));
        List<DayTotal> trend = IntStream.range(0, TREND_DAYS).mapToObj(from::plusDays)
                .map(day -> new DayTotal(day, byDay.getOrDefault(day, BigDecimal.ZERO)))
                .toList();

        return new Dashboard(portfolio.getPrincipal(), portfolio.getActiveLoans(), portfolio.getBalance(),
                portfolio.getPaidAmount(), percent(portfolio.getPaidAmount(), portfolio.getTotalAmount()),
                portfolio.getOverdueLoans(), portfolio.getOverdueBalance(),
                percent(portfolio.getOverdueBalance(), portfolio.getBalance()),
                portfolio.getVeryLateLoans(), portfolio.getVeryLateBalance(),
                users.countActiveUsersByRole(User.UserRole.COBRADOR),
                collectedToday.getCount(), collectedToday.getTotal(), trend, today, levels,
                trafficLight(today, levels, portfolio));
    }

    /** Cuántos préstamos hay en cada color y cuáles llevan más tiempo atrasados. */
    private TrafficLight trafficLight(LocalDate today, DelinquencyPolicy.Ranges levels,
                                      LoanRepository.PortfolioTotals portfolio) {
        List<LateLoan> late = loans.findDueUntil(today.minusDays(1)).stream()
                .filter(l -> l.getBalance().signum() > 0 || l.getNextPaymentDate() != null)
                .map(l -> {
                    int days = DelinquencyPolicy.daysOverdue(l.getStatus(), l.getNextPaymentDate(), l.getDueDate(),
                            l.getBalance(), today);
                    return new LateLoan(l.getId().toString(), l.getLoanCode(), l.getClient().getFullName(), days,
                            DelinquencyPolicy.levelFor(l.getStatus(), days, levels), l.getBalance());
                })
                .sorted(Comparator.comparingInt(LateLoan::daysOverdue).reversed())
                .toList();
        List<Level> counts = Stream.of(DelinquencyPolicy.ON_TIME, DelinquencyPolicy.LATE, DelinquencyPolicy.VERY_LATE,
                        DelinquencyPolicy.PROLONGED)
                .map(level -> new Level(level, DelinquencyPolicy.ON_TIME.equals(level)
                        ? Math.max(0, portfolio.getActiveLoans() - late.size())
                        : late.stream().filter(l -> l.level().equals(level)).count()))
                .toList();
        return new TrafficLight(counts, late.stream().limit(LATE_LIST).toList());
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? BigDecimal.ZERO
                : part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP);
    }

    /** carteraEnRiesgo: porcentaje del saldo que pertenece a préstamos con al menos una cuota vencida. */
    public record Dashboard(BigDecimal capitalColocado, long prestamosActivos, BigDecimal saldoPendiente,
                            BigDecimal montoRecuperado, BigDecimal tasaRecuperacion,
                            long morosos, BigDecimal saldoVencido, BigDecimal carteraEnRiesgo,
                            long muyAtrasados, BigDecimal saldoMuyAtrasado,
                            long cobradoresActivos, long pagosHoy, BigDecimal montoRecuperadoHoy,
                            List<DayTotal> cobranzaDiaria, LocalDate fecha, DelinquencyPolicy.Ranges rangos,
                            TrafficLight semaforo) {
    }

    public record TrafficLight(List<Level> levels, List<LateLoan> late) {
    }

    public record Level(String level, long loans) {
    }

    public record LateLoan(String loanId, String loanCode, String clientName, int daysOverdue, String level,
                           BigDecimal balance) {
    }

    public record DayTotal(LocalDate fecha, BigDecimal total) {
    }
}
