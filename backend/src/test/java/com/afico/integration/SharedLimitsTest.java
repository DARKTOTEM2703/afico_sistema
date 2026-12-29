package com.afico.integration;

import com.afico.infrastructure.adapter.out.persistence.JdbcSummaryStore;
import com.afico.infrastructure.security.ClientIpResolver;
import com.afico.infrastructure.security.RateLimitingFilter;
import com.afico.infrastructure.security.RequestCounter;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Cada objeto creado aquí hace de una instancia distinta de la API sobre la misma base. */
class SharedLimitsTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void elLimiteDePeticionesSeSumaEntreInstancias() throws Exception {
        String ip = UUID.randomUUID().toString();
        // Un cambio de minuto a media prueba reiniciaría la cuenta: se espera si falta poco
        long left = 60_000 - System.currentTimeMillis() % 60_000;
        if (left < 5_000) {
            Thread.sleep(left + 100);
        }
        var first = instance();
        var second = instance();
        assertThat(IntStream.range(0, 4).map(i -> send(i % 2 == 0 ? first : second, ip))).containsOnly(200);
        assertThat(send(first, ip)).isEqualTo(429);
        assertThat(send(second, ip)).isEqualTo(429);
        assertThat(send(second, UUID.randomUUID().toString())).isEqualTo(200);
    }

    @Test
    void noPierdeCuentasConPeticionesSimultaneas() {
        String ip = UUID.randomUUID().toString();
        var counter = new RequestCounter(jdbc);
        IntStream.range(0, 50).parallel().forEach(i -> counter.increment(ip));
        assertThat(jdbc.queryForObject("SELECT sum(hits) FROM request_counters WHERE client_ip = ?", Integer.class, ip))
                .isEqualTo(50);
    }

    @Test
    void borraSoloLasVentanasViejas() {
        String ip = UUID.randomUUID().toString();
        var counter = new RequestCounter(jdbc);
        counter.increment(ip);
        jdbc.update("INSERT INTO request_counters VALUES (?, now() - interval '10 minutes', 9)", ip);
        counter.deleteOldWindows();
        assertThat(jdbc.queryForObject("SELECT sum(hits) FROM request_counters WHERE client_ip = ?", Integer.class, ip))
                .isEqualTo(1);
    }

    @Test
    void laCuotaDeIaYElTurnoSonComunes() {
        var first = new JdbcSummaryStore(jdbc);
        var second = new JdbcSummaryStore(jdbc);
        LocalDate day = LocalDate.of(2000, 1, 1);
        assertThat(first.consumeQuota(day, 2)).isTrue();
        assertThat(second.consumeQuota(day, 2)).isTrue();
        assertThat(first.consumeQuota(day, 2)).isFalse();
        assertThat(second.consumeQuota(day.plusDays(1), 2)).isTrue();
        assertThat(second.consumeQuota(day.plusDays(2), 0)).isFalse();

        assertThat(first.tryStart()).isTrue();
        assertThat(second.tryStart()).isFalse();
        first.finish();
        assertThat(second.tryStart()).isTrue();
        jdbc.update("UPDATE ai_summary_state SET generating_until = now() - interval '1 second'"); // instancia caída
        assertThat(first.tryStart()).isTrue();
        first.finish();

        first.save("cifras", "{}");
        assertThat(second.findFor("cifras")).contains("{}");
        assertThat(second.findFor("otras cifras")).isEmpty();
    }

    private RateLimitingFilter instance() {
        return new RateLimitingFilter(4, new ClientIpResolver(0, ""), new RequestCounter(jdbc));
    }

    private static int send(RateLimitingFilter filter, String ip) {
        var request = new MockHttpServletRequest("GET", "/api/v1/loans");
        request.setRemoteAddr(ip);
        var response = new MockHttpServletResponse();
        try {
            filter.doFilter(request, response, new MockFilterChain());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return response.getStatus();
    }
}
