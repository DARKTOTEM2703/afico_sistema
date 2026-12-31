package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Regresiones halladas probando las pantallas. */
class QaPantallaTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void reenviarUnAltaNoCreaOtroPrestamo() {
        Session operator = login(User.UserRole.OPERADOR);
        var client = client();
        Map<String, Object> request = loanRequest(client, null);
        request.put("requestId", UUID.randomUUID());

        Response first = create(operator, request);
        Response again = create(operator, request);

        assertThat(first.status()).as(first.body().toString()).isEqualTo(201);
        assertThat(again.status()).as(again.body().toString()).isEqualTo(201);
        assertThat(again.body().path("id").asLong()).isEqualTo(first.body().path("id").asLong());
        assertThat(loansOf(client.getId())).isEqualTo(1);

        request.put("principalAmount", 2000); // el mismo identificador no sirve para otro préstamo
        assertThat(create(operator, request).status()).isEqualTo(409);
        assertThat(loansOf(client.getId())).isEqualTo(1);
    }

    @Test
    void losEnviosSimultaneosCreanUnSoloPrestamo() {
        Session operator = login(User.UserRole.OPERADOR);
        var client = client();
        Map<String, Object> request = loanRequest(client, null);
        request.put("requestId", UUID.randomUUID());

        var pool = Executors.newFixedThreadPool(5);
        try {
            var sent = IntStream.range(0, 5)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> create(operator, request), pool))
                    .toList();
            assertThat(sent.stream().map(CompletableFuture::join).map(Response::status)).containsOnly(201);
        } finally {
            pool.shutdown();
        }
        assertThat(loansOf(client.getId())).isEqualTo(1);
    }

    @Test
    void unAltaRechazadaDejaLibreElIdentificador() {
        Session operator = login(User.UserRole.OPERADOR);
        var client = client();
        Map<String, Object> request = loanRequest(client, null);
        request.put("requestId", UUID.randomUUID());
        request.put("collectorId", UUID.randomUUID());
        assertThat(create(operator, request).status()).isEqualTo(404);

        request.remove("collectorId");
        assertThat(create(operator, request).status()).isEqualTo(201);
    }

    @Test
    void elCorreoNoDistingueMayusculas() {
        Session admin = login(User.UserRole.ADMIN);
        String email = "Mayus." + UUID.randomUUID() + "@Prueba.local";

        assertThat(newUser(admin, "Persona", email, "9990000000").status()).isEqualTo(201);
        assertThat(newUser(admin, "Persona", email.toUpperCase(Locale.ROOT), "9990000000").status()).isEqualTo(409);

        Response entered = call(HttpMethod.POST, "/api/v1/auth/login", null,
                Map.of("email", email.toUpperCase(Locale.ROOT), "password", "temporal-123"));
        assertThat(entered.status()).as(entered.body().toString()).isEqualTo(200);
    }

    @Test
    void unNombreOTelefonoLargoSeSenalaEnSuCampo() {
        Session admin = login(User.UserRole.ADMIN);

        Response response = newUser(admin, "n".repeat(101), UUID.randomUUID() + "@prueba.local", "9".repeat(21));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.body().path("fields").has("fullName")).isTrue();
        assertThat(response.body().path("fields").has("phoneNumber")).isTrue();
    }

    @Test
    void laContrasenaTemporalNoPuedeQuedarseComoDefinitiva() {
        Session admin = login(User.UserRole.ADMIN);
        String email = UUID.randomUUID() + "@prueba.local";
        newUser(admin, "Persona", email, null);
        String token = call(HttpMethod.POST, "/api/v1/auth/login", null,
                Map.of("email", email, "password", "temporal-123")).body().path("token").asText();

        Response same = call(HttpMethod.POST, "/api/v1/auth/change-password-authenticated", token,
                Map.of("currentPassword", "temporal-123", "newPassword", "temporal-123"));

        assertThat(same.status()).as(same.body().toString()).isEqualTo(422);
        assertThat(users.findByEmail(email).orElseThrow().getRequiresPasswordChange()).isTrue();
    }

    @Test
    void unReembolsoParcialSeDescuentaEnPagosYEnElTablero() {
        Session admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = createLoan(operator, client(), null);
        BigDecimal before = collectedToday(admin);
        long payment = pay(operator, loan, "300", UUID.randomUUID()).body().path("paymentId").asLong();

        long id = call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments", operator.token(),
                Map.of("type", "PAYMENT_REFUND", "paymentId", payment, "amount", 100, "reason", "Cobro de más"))
                .body().path("id").asLong();
        call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments/" + id + "/authorize", admin.token(), Map.of("cashDeliveredBy", "OFFICE"));
        assertThat(call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments/" + id + "/execute",
                operator.token(), Map.of("reference", "comprobante")).status()).isEqualTo(200);

        JsonNode listed = call(HttpMethod.GET, "/api/v1/payments/loan/" + loan, operator.token(), null).body().path(0);
        assertThat(listed.path("status").asText()).isEqualTo("COMPLETED");
        assertThat(listed.path("refundedAmount").decimalValue()).isEqualByComparingTo("100");
        assertThat(collectedToday(admin).subtract(before)).isEqualByComparingTo("200");
    }

    private BigDecimal collectedToday(Session office) {
        Response response = call(HttpMethod.GET, "/api/v1/loans/dashboard", office.token(), null);
        assertThat(response.status()).as(response.body().toString()).isEqualTo(200);
        JsonNode trend = response.body().path("cobranzaDiaria");
        BigDecimal today = response.body().path("montoRecuperadoHoy").decimalValue();
        assertThat(trend.path(trend.size() - 1).path("total").decimalValue()).isEqualByComparingTo(today);
        return today;
    }

    private Response create(Session office, Map<String, Object> request) {
        return call(HttpMethod.POST, "/api/v1/loans", office.token(), request);
    }

    private Response newUser(Session admin, String name, String email, String phone) {
        var request = new java.util.HashMap<String, Object>(Map.of("fullName", name, "email", email,
                "role", "OPERADOR", "password", "temporal-123"));
        request.put("phoneNumber", phone);
        return call(HttpMethod.POST, "/api/v1/users", admin.token(), request);
    }

    private int loansOf(Long clientId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM loans WHERE client_id = ?", Integer.class, clientId);
    }
}
