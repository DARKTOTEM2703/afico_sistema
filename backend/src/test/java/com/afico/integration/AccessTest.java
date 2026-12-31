package com.afico.integration;

import com.afico.domain.model.User.UserRole;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Quién puede ver y hacer qué. */
class AccessTest extends IntegrationTest {

    @Autowired private JdbcTemplate jdbc;

    @Test
    void unaSolicitudDePrestamoQuedaPendienteDeRevision() {
        String phone = "999" + java.util.concurrent.ThreadLocalRandom.current().nextLong(1_000_000, 9_999_999);
        var request = Map.of("fullName", "Persona Solicitante", "phone", phone, "address", "Calle 60, Centro",
                "geoLat", 20.9674, "geoLng", -89.6237, "requestedAmount", 1500);
        assertThat(call(HttpMethod.POST, "/api/v1/loans/applications", login(UserRole.OPERADOR).token(), request).status())
                .isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT status FROM loan_applications WHERE phone = ?", String.class, phone))
                .isEqualTo("PENDING_REVIEW");
    }

    @Test
    void cadaCobradorSoloVeYCobraSuCartera() {
        var office = login(UserRole.OPERADOR);
        var mine = login(UserRole.COBRADOR);
        var other = login(UserRole.COBRADOR);
        var client = client();
        long loan = createLoan(office, client, mine.user());

        assertThat(call(HttpMethod.GET, "/api/v1/loans", mine.token(), null).body()).hasSize(1);
        assertThat(call(HttpMethod.GET, "/api/v1/loans", other.token(), null).body()).isEmpty();
        assertThat(call(HttpMethod.GET, "/api/v1/clients", other.token(), null).body()).isEmpty();
        assertThat(call(HttpMethod.GET, "/api/v1/loans?search=" + client.getFullName().split(" ")[0], mine.token(), null).body()).hasSize(1);
        assertThat(call(HttpMethod.GET, "/api/v1/loans?search=no-existe", mine.token(), null).body()).isEmpty();
        assertThat(call(HttpMethod.GET, "/api/v1/loans/" + loan, other.token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/v1/loans/" + loan + "/schedule", other.token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/v1/clients/" + client.getId(), other.token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/v1/payments/loan/" + loan, other.token(), null).status()).isEqualTo(403);
        assertThat(pay(other, loan, "10", UUID.randomUUID()).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/v1/payments", mine.token(), null).status()).isEqualTo(403);
    }

    @Test
    void elCobradorNoRecibeElCodigoQueProbariaLaVisita() {
        var office = login(UserRole.OPERADOR);
        var collector = login(UserRole.COBRADOR);
        var client = client();
        createLoan(office, client, collector.user());

        assertThat(call(HttpMethod.GET, "/api/v1/clients/" + client.getId(), office.token(), null).body().has("qrToken")).isTrue();
        assertThat(call(HttpMethod.GET, "/api/v1/clients/" + client.getId(), collector.token(), null).body().has("qrToken")).isFalse();
        assertThat(call(HttpMethod.GET, "/api/v1/clients", collector.token(), null).body().toString())
                .doesNotContain(client.getQrToken().toString());
    }

    @Test
    void elEnlaceDelPortalCaducaSeReemplazaYSeRevoca() {
        var office = login(UserRole.OPERADOR);
        var client = client();
        createLoan(office, client, null);
        String link = "/api/v1/clients/" + client.getId() + "/portal-link";

        String first = token(call(HttpMethod.POST, link, office.token(), null));
        assertThat(call(HttpMethod.GET, "/api/v1/loans/by-magic-link/" + first, null, null).body()).hasSize(1);
        assertThat(call(HttpMethod.GET, "/api/v1/payments/by-magic-link/" + first, null, null).status()).isEqualTo(200);

        String second = token(call(HttpMethod.POST, link, office.token(), null));
        assertThat(portalStatus(first)).isEqualTo(404);
        assertThat(portalStatus(second)).isEqualTo(200);

        var stored = clients.findById(client.getId()).orElseThrow();
        stored.setMagicLinkExpiresAt(LocalDateTime.now().minusMinutes(1));
        clients.saveAndFlush(stored);
        assertThat(portalStatus(second)).isEqualTo(404);

        String third = token(call(HttpMethod.POST, link, office.token(), null));
        assertThat(call(HttpMethod.DELETE, link, office.token(), null).status()).isEqualTo(204);
        assertThat(portalStatus(third)).isEqualTo(404);
        assertThat(portalStatus("no-es-un-uuid")).isEqualTo(404);
    }

    @Test
    void altaDeClienteYBusqueda() {
        var office = login(UserRole.OPERADOR);
        String phone = "998" + (System.nanoTime() % 9_000_000 + 1_000_000);
        var request = Map.of("fullName", "Zulema Único " + phone, "phone", phone, "address", "Calle 1");

        var created = call(HttpMethod.POST, "/api/v1/clients", office.token(), request);
        assertThat(created.status()).as(created.body().toString()).isEqualTo(201);
        assertThat(created.body().path("clientCode").asText()).startsWith("CLI");
        assertThat(call(HttpMethod.POST, "/api/v1/clients", office.token(), request).status()).isEqualTo(409);
        assertThat(call(HttpMethod.POST, "/api/v1/clients", office.token(), Map.of("fullName", "X")).status()).isEqualTo(400);

        var found = call(HttpMethod.GET, "/api/v1/clients?search=" + phone, office.token(), null);
        assertThat(found.body()).hasSize(1);
        assertThat(found.raw().getHeader("X-Total-Count")).isEqualTo("1");
    }

    @Test
    void rastreoYDocumentosSegunElRol() {
        var office = login(UserRole.OPERADOR);
        var collector = login(UserRole.COBRADOR);

        assertThat(call(HttpMethod.POST, "/api/v1/gps/location", collector.token(),
                Map.of("latitude", 20.97, "longitude", -89.62, "accuracy", 12)).status()).isEqualTo(204);
        assertThat(call(HttpMethod.GET, "/api/v1/gps/collectors", collector.token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/v1/gps/collectors", office.token(), null).body().toString())
                .contains(collector.user().getId().toString());
        assertThat(call(HttpMethod.GET, "/api/v1/files/presigned-url?objectName=loan-documents/ine.jpg",
                collector.token(), null).status()).isEqualTo(403);
    }

    @Test
    void loInternoNoEsPublico() {
        for (String url : new String[]{"/api/v1/loans", "/api/v1/clients", "/api/v1/users", "/api/v1/gps/collectors",
                "/actuator/env", "/actuator/metrics"}) {
            assertThat(call(HttpMethod.GET, url, null, null).status()).as(url).isIn(401, 403);
        }
        assertThat(call(HttpMethod.GET, "/actuator/health", null, null).status()).isEqualTo(200);
        assertThat(call(HttpMethod.GET, "/v3/api-docs", null, null).status()).isEqualTo(404);
    }

    private int portalStatus(String token) {
        return call(HttpMethod.GET, "/api/v1/clients/magic-link/" + token, null, null).status();
    }

    private static String token(Response issued) {
        assertThat(issued.status()).isEqualTo(200);
        String url = issued.body().path("url").asText();
        return url.substring(url.indexOf("token=") + 6);
    }

    @Test
    void laRutaPriorizaYExplica() {
        var office = login(UserRole.OPERADOR);
        var collector = login(UserRole.COBRADOR);
        long late = createLoan(office, client(), collector.user());
        long dueToday = createLoan(office, client(), collector.user());
        jdbc.update("UPDATE loans SET next_payment_date = ? WHERE id = ?", LocalDate.now(), dueToday);
        jdbc.update("UPDATE loans SET next_payment_date = ? WHERE id = ?", LocalDate.now().minusDays(7), late);
        jdbc.update("UPDATE payment_schedules SET due_date = due_date - 7 WHERE loan_id = ?", late);

        var route = call(HttpMethod.GET, "/api/v1/loans/route", collector.token(), null).body();

        assertThat(route).hasSize(2);
        assertThat(route.path(0).path("loanId").asLong()).isEqualTo(late);
        assertThat(route.path(0).path("priority").asInt()).isPositive();
        assertThat(route.path(0).path("reasons").toString())
                .contains("7 días de atraso", "Mañana pasa a requerir seguimiento", "cuotas por cobrar", "No ha hecho ningún pago");
        assertThat(route.path(1).path("reasons").path(0).asText()).isEqualTo("Vence hoy");
    }

    @Test
    void elResumenConIaEsDeOficinaYSinClaveEstaApagado() {
        String url = "/api/v1/insights/portfolio-summary";
        var office = login(UserRole.GERENTE);

        assertThat(call(HttpMethod.GET, url, null, null).status()).isEqualTo(401);
        assertThat(call(HttpMethod.POST, url, login(UserRole.COBRADOR).token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, url, office.token(), null).body().path("enabled").asBoolean(true)).isFalse();
        assertThat(call(HttpMethod.POST, url, office.token(), null).status()).isEqualTo(422);
    }
}
