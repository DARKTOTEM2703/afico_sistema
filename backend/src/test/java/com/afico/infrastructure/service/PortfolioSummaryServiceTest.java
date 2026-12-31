package com.afico.infrastructure.service;

import com.afico.domain.service.DelinquencyPolicy;
import com.afico.application.port.out.PortfolioNarratorPort;
import com.afico.application.port.out.PortfolioNarratorPort.Narrative;
import com.afico.application.port.out.SummaryStorePort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.ServiceUnavailableException;
import com.afico.infrastructure.service.DashboardService.Dashboard;
import com.afico.infrastructure.service.DashboardService.DayTotal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PortfolioSummaryServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);

    private final PortfolioNarratorPort narrator = mock(PortfolioNarratorPort.class);
    private final DashboardService dashboard = mock(DashboardService.class);
    private final SummaryStorePort store = new MemoryStore();
    private final PortfolioSummaryService service = new PortfolioSummaryService(narrator, dashboard,
            store, new ObjectMapper().findAndRegisterModules(),
            Clock.fixed(TODAY.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC), 2);

    @BeforeEach
    void setUp() {
        when(narrator.isConfigured()).thenReturn(true);
        when(dashboard.current()).thenReturn(figures(10));
        when(narrator.describe(anyString())).thenReturn(narrative("La cartera va bien"));
    }

    @Test
    void sinClaveNoLlamaAlModelo() {
        when(narrator.isConfigured()).thenReturn(false);

        assertThat(service.isEnabled()).isFalse();
        assertThatThrownBy(service::summarize).isInstanceOf(BusinessRuleException.class);
        verify(narrator, never()).describe(anyString());
    }

    @Test
    void sinPrestamosActivosNoLlamaAlModelo() {
        when(dashboard.current()).thenReturn(figures(0));

        assertThatThrownBy(service::summarize).isInstanceOf(BusinessRuleException.class);
        verify(narrator, never()).describe(anyString());
    }

    @Test
    void enviaTotalesYaCalculados() {
        service.summarize();

        var sent = ArgumentCaptor.forClass(String.class);
        verify(narrator).describe(sent.capture());
        assertThat(sent.getValue()).contains("28 de diciembre de 2026", "Préstamos activos: 10",
                "$12,345.60", "35.5%", "últimos 7 días, incluido hoy: $700.00", "7 días anteriores: $1,400.00");
    }

    @Test
    void descartaLasFrasesConCifrasInventadas() {
        when(narrator.describe(anyString())).thenReturn(new Narrative("Hay $12,345.60 por cobrar",
                List.of("3 préstamos con atraso", "El promedio del sector es 12%"),
                List.of("Visitar a los 3 atrasados", "Cobrar $9,999.00 esta semana")));

        var summary = service.summarize();

        assertThat(summary.findings()).containsExactly("3 préstamos con atraso");
        assertThat(summary.actions()).containsExactly("Visitar a los 3 atrasados");
        assertThat(summary.omitted()).isEqualTo(2);
    }

    @Test
    void siElTitularTraeUnaCifraInventadaSeDescartaTodo() {
        when(narrator.describe(anyString())).thenReturn(narrative("La cartera creció 48%"));

        assertThatThrownBy(service::summarize).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void siLaCarteraNoCambioReutilizaElResumen() {
        assertThat(service.summarize()).isEqualTo(service.summarize());
        verify(narrator, times(1)).describe(anyString());
    }

    @Test
    void respetaElLimiteDiario() {
        for (int loans = 1; loans <= 2; loans++) {
            when(dashboard.current()).thenReturn(figures(loans));
            service.summarize();
        }
        when(dashboard.current()).thenReturn(figures(3));

        assertThatThrownBy(service::summarize).isInstanceOf(BusinessRuleException.class).hasMessageContaining("límite de 2");
        verify(narrator, times(2)).describe(anyString());
    }

    @Test
    void dosPeticionesALaVezHacenUnaSolaLlamada() {
        when(narrator.describe(anyString())).thenAnswer(call -> {
            Thread other = new Thread(() -> assertThatThrownBy(service::summarize).isInstanceOf(ConflictException.class));
            other.start();
            other.join();
            return narrative("La cartera va bien");
        });

        service.summarize();

        verify(narrator, times(1)).describe(anyString());
    }

    private static Narrative narrative(String headline) {
        return new Narrative(headline, List.of(), List.of());
    }

    private static Dashboard figures(long activeLoans) {
        BigDecimal balance = new BigDecimal("12345.60");
        List<DayTotal> days = IntStream.range(0, 14)
                .mapToObj(i -> new DayTotal(TODAY.minusDays(13L - i), new BigDecimal(i < 7 ? "200" : "100")))
                .toList();
        return new Dashboard(new BigDecimal("20000"), activeLoans, balance, new BigDecimal("8000"),
                new BigDecimal("35.50"), 3, new BigDecimal("5000"), new BigDecimal("40.50"), 1,
                new BigDecimal("1000"), 2, 4, new BigDecimal("100"), days, TODAY, DelinquencyPolicy.Ranges.DEFAULT,
                new DashboardService.TrafficLight(List.of(), List.of()));
    }

    @Test
    void siElModeloFallaLiberaElTurno() {
        when(narrator.describe(anyString())).thenThrow(new ServiceUnavailableException("caído", null))
                .thenReturn(narrative("La cartera va bien"));

        assertThatThrownBy(service::summarize).isInstanceOf(ServiceUnavailableException.class);
        assertThat(service.summarize().headline()).isEqualTo("La cartera va bien");
    }

    /** Misma semántica que la tabla; el SQL real se prueba en SharedLimitsTest. */
    private static class MemoryStore implements SummaryStorePort {
        private boolean busy;
        private int used;
        private String figures;
        private String summary;

        @Override
        public synchronized boolean tryStart() {
            boolean free = !busy;
            busy = true;
            return free;
        }

        @Override
        public synchronized void finish() {
            busy = false;
        }

        @Override
        public boolean consumeQuota(LocalDate day, int dailyLimit) {
            return used++ < dailyLimit;
        }

        @Override
        public Optional<String> findFor(String wanted) {
            return wanted.equals(figures) ? Optional.of(summary) : Optional.empty();
        }

        @Override
        public void save(String newFigures, String newSummary) {
            figures = newFigures;
            summary = newSummary;
        }
    }
}
