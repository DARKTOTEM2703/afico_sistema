package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DevolucionYPrimerPagoTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void restaurarFecha() {
        jdbc.update("DELETE FROM simulation_date_changes");
    }

    @Test
    void elEfectivoPorEntregarSoloBajaSiLoEntregaElCobradorOFueErrorDeCaptura() {
        Session admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        Session collector = login(User.UserRole.COBRADOR);

        for (var source : List.of("OFFICE", "COLLECTOR", "CAPTURE_ERROR")) {
            long loan = createLoan(admin, client(), collector.user());
            long payment = pay(collector, loan, "300", UUID.randomUUID()).body().path("paymentId").asLong();
            String action = requestRefund(operator, loan, payment);

            Response missing = call(HttpMethod.POST, action + "/authorize", admin.token(), null);
            assertThat(missing.status()).isEqualTo(422);
            assertThat(missing.body().toString()).contains("quién entrega el dinero");
            Response authorized = call(HttpMethod.POST, action + "/authorize", admin.token(),
                    Map.of("cashDeliveredBy", source));
            assertThat(authorized.body().path("cashDeliveredBy").asText()).isEqualTo(source);
            assertThat(deducted(collector, payment)).isZero(); // autorizada todavía no es entregada

            execute(operator, action);

            assertThat(deducted(collector, payment)).isEqualTo(source.equals("OFFICE") ? 0 : 100);
            JsonNode row = call(HttpMethod.GET, "/api/v1/loans/" + loan + "/adjustments", admin.token(), null)
                    .body().path(0);
            assertThat(row.path("cashDeliveredBy").asText()).isEqualTo(source); // se conserva al registrar
        }
    }

    @Test
    void unaDevolucionAnteriorSinElDatoNoSeResta() {
        Session admin = login(User.UserRole.ADMIN);
        Session collector = login(User.UserRole.COBRADOR);
        long loan = createLoan(admin, client(), collector.user());
        long payment = pay(collector, loan, "300", UUID.randomUUID()).body().path("paymentId").asLong();
        String action = requestRefund(login(User.UserRole.OPERADOR), loan, payment);
        call(HttpMethod.POST, action + "/authorize", admin.token(), Map.of("cashDeliveredBy", "COLLECTOR"));
        jdbc.update("UPDATE loan_adjustments SET cash_delivered_by = NULL WHERE payment_id = ?", payment);

        execute(admin, action);

        assertThat(deducted(collector, payment)).isZero();
    }

    @Test
    void elPrimerPagoNoPasaDe90DiasDesdeLaFechaDeNegocio() {
        Session admin = login(User.UserRole.ADMIN);
        assertThat(call(HttpMethod.GET, "/api/v1/simulation/mode", admin.token(), null).body()
                .path("maxDaysToFirstPayment").asInt()).isEqualTo(90);
        assertLimit(admin, LocalDate.now());

        LocalDate later = LocalDate.now().plusDays(400);
        assertThat(call(HttpMethod.PUT, "/api/v1/simulation/date", admin.token(), Map.of("date", later.toString()))
                .status()).isEqualTo(200);
        assertLimit(admin, later);
    }

    private void assertLimit(Session office, LocalDate today) {
        for (String frequency : List.of("DAILY", "WEEKLY", "BIWEEKLY", "MONTHLY")) {
            Map<String, Object> request = loanRequest(client(), null);
            request.put("frequency", frequency);
            request.put("startDate", today.plusDays(91).toString());
            for (String url : List.of("/api/v1/loans", "/api/v1/loans/preview")) {
                Response rejected = call(HttpMethod.POST, url, office.token(), request);
                assertThat(rejected.status()).isEqualTo(422);
                assertThat(rejected.body().toString()).contains("90 días", today.plusDays(90).toString());
            }
            request.put("startDate", today.plusDays(90).toString());
            assertThat(call(HttpMethod.POST, "/api/v1/loans", office.token(), request).status()).isEqualTo(201);
        }
    }

    private String requestRefund(Session office, long loan, long payment) {
        String base = "/api/v1/loans/" + loan + "/adjustments";
        Response created = call(HttpMethod.POST, base, office.token(),
                Map.of("type", "PAYMENT_REFUND", "paymentId", payment, "amount", 100, "reason", "ejemplo"));
        assertThat(created.status()).isEqualTo(200);
        return base + "/" + created.body().path("id").asLong();
    }

    private void execute(Session office, String action) {
        assertThat(call(HttpMethod.POST, action + "/execute", office.token(), Map.of("reference", "ejemplo"))
                .status()).isEqualTo(200);
    }

    private int deducted(Session collector, long payment) {
        for (JsonNode row : call(HttpMethod.GET, "/api/v1/payments/today", collector.token(), null).body()) {
            if (row.path("id").asLong() == payment) {
                return row.path("cashDeducted").asInt(-1);
            }
        }
        throw new AssertionError("El cobro no aparece en los de hoy");
    }
}
