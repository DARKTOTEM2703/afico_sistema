package com.afico.infrastructure.service;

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
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Indicadores de la cartera activa, calculados por la base (no carga préstamos en memoria). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private static final int TREND_DAYS = 14;

    private final LoanRepository loans;
    private final PaymentRepository payments;
    private final UserRepository users;
    private final Clock clock;

    public Dashboard current() {
        LocalDate today = LocalDate.now(clock);
        var portfolio = loans.portfolioTotals(today, today.minusDays(DelinquencyPolicy.GRACE_DAYS));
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
                collectedToday.getCount(), collectedToday.getTotal(), trend);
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
                            List<DayTotal> cobranzaDiaria) {
    }

    public record DayTotal(LocalDate fecha, BigDecimal total) {
    }
}
