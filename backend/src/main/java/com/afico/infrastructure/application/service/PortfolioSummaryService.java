package com.afico.infrastructure.application.service;

import com.afico.application.port.out.PortfolioNarratorPort;
import com.afico.application.port.out.PortfolioNarratorPort.Narrative;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.ServiceUnavailableException;
import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.application.service.DashboardService.Dashboard;
import com.afico.infrastructure.application.service.DashboardService.DayTotal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Resumen ejecutivo de la cartera redactado por un modelo de lenguaje.
 *
 * Solo salen del sistema totales agregados: ningún nombre, teléfono, domicilio ni préstamo individual.
 * El modelo redacta pero no calcula: toda frase con una cifra que no esté en los datos se descarta.
 * No es transaccional a propósito, para no retener una conexión de base de datos durante la llamada.
 */
@Service
public class PortfolioSummaryService {

    private static final Locale MEXICO = new Locale("es", "MX");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:,\\d{3})*(?:\\.\\d+)?");
    private static final int WEEK = 7;

    private final PortfolioNarratorPort narrator;
    private final DashboardService dashboard;
    private final Clock clock;
    private final int dailyLimit;

    private final ReentrantLock generating = new ReentrantLock();
    private Dashboard lastFigures;
    private PortfolioSummary lastSummary;
    private LocalDate countedDay;
    private int generatedToday;

    public PortfolioSummaryService(PortfolioNarratorPort narrator, DashboardService dashboard, Clock clock,
                                   @Value("${app.ai.max-summaries-per-day}") int dailyLimit) {
        this.narrator = narrator;
        this.dashboard = dashboard;
        this.clock = clock;
        this.dailyLimit = dailyLimit;
    }

    public boolean isEnabled() {
        return narrator.isConfigured();
    }

    /** Si la cartera no ha cambiado devuelve el resumen anterior, sin otra llamada con costo. */
    public PortfolioSummary summarize() {
        if (!isEnabled()) {
            throw new BusinessRuleException("El resumen con IA no está activado");
        }
        if (!generating.tryLock()) {
            throw new ConflictException("Ya se está generando un resumen. Espere un momento.");
        }
        try {
            Dashboard figures = dashboard.current();
            if (figures.prestamosActivos() == 0) {
                throw new BusinessRuleException("Aún no hay préstamos activos que resumir");
            }
            if (!figures.equals(lastFigures)) {
                consumeQuota();
                lastSummary = verified(describe(figures));
                lastFigures = figures;
            }
            return lastSummary;
        } finally {
            generating.unlock();
        }
    }

    private void consumeQuota() {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(countedDay)) {
            countedDay = today;
            generatedToday = 0;
        }
        if (generatedToday >= dailyLimit) {
            throw new BusinessRuleException("Se alcanzó el límite de " + dailyLimit + " resúmenes con IA por día");
        }
        generatedToday++;
    }

    private PortfolioSummary verified(Described described) {
        Narrative text = described.narrative();
        Set<BigDecimal> known = numbersIn(described.figures());
        if (!known.containsAll(numbersIn(text.headline()))) {
            throw new ServiceUnavailableException(
                    "El resumen traía cifras que no coinciden con los datos y se descartó. Intente de nuevo.", null);
        }
        List<String> findings = supported(text.findings(), known);
        List<String> actions = supported(text.actions(), known);
        int omitted = text.findings().size() + text.actions().size() - findings.size() - actions.size();
        return new PortfolioSummary(text.headline(), findings, actions, omitted, LocalDateTime.now(clock));
    }

    private static List<String> supported(List<String> sentences, Set<BigDecimal> known) {
        return sentences.stream().filter(sentence -> known.containsAll(numbersIn(sentence))).toList();
    }

    private static Set<BigDecimal> numbersIn(String text) {
        return NUMBER.matcher(text).results()
                .map(match -> new BigDecimal(match.group().replace(",", "")).stripTrailingZeros())
                .collect(Collectors.toSet());
    }

    private Described describe(Dashboard d) {
        List<DayTotal> days = d.cobranzaDiaria();
        int lastWeek = days.size() - WEEK;
        String figures = """
                Indicadores al %s (el día de hoy aún no termina)

                Préstamos activos: %d
                Capital colocado en préstamos activos: %s
                Recuperado de esos préstamos: %s (%s del total a pagar)
                Saldo por cobrar: %s
                Préstamos con al menos un día de atraso: %d, con saldo de %s (%s del saldo por cobrar)
                De ellos, con más de %d días de atraso: %d, con saldo de %s
                Cobrado hoy: %s en %d pagos
                Cobrado en los últimos 7 días, incluido hoy: %s
                Cobrado en los 7 días anteriores: %s
                Cobradores activos: %d
                Los domingos no vencen cuotas.
                """.formatted(LocalDate.now(clock).format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", MEXICO)),
                d.prestamosActivos(), money(d.capitalColocado()),
                money(d.montoRecuperado()), percent(d.tasaRecuperacion()),
                money(d.saldoPendiente()),
                d.morosos(), money(d.saldoVencido()), percent(d.carteraEnRiesgo()),
                DelinquencyPolicy.GRACE_DAYS, d.muyAtrasados(), money(d.saldoMuyAtrasado()),
                money(d.montoRecuperadoHoy()), d.pagosHoy(),
                money(total(days.subList(lastWeek, days.size()))),
                money(total(days.subList(lastWeek - WEEK, lastWeek))),
                d.cobradoresActivos());
        return new Described(figures, narrator.describe(figures));
    }

    private static BigDecimal total(List<DayTotal> days) {
        return days.stream().map(DayTotal::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(MEXICO).format(amount);
    }

    private static String percent(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString() + "%";
    }

    private record Described(String figures, Narrative narrative) {
    }

    /** @param omitted frases descartadas por citar cifras que no están en los datos */
    public record PortfolioSummary(String headline, List<String> findings, List<String> actions, int omitted,
                                   LocalDateTime generatedAt) {
    }
}
