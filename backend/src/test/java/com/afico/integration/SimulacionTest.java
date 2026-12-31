package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

/** Modo simulación: candados, condonación, dashboard y comparación de ofertas. */
class SimulacionTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void elModoEsSimulacionYNingunRolPuedeCambiarlo() {
        for (User.UserRole role : List.of(User.UserRole.ADMIN, User.UserRole.GERENTE, User.UserRole.OPERADOR,
                User.UserRole.COBRADOR)) {
            Session session = login(role);
            Response mode = call(HttpMethod.GET, "/api/v1/simulation/mode", session.token(), null);
            assertThat(mode.body().path("mode").asText()).isEqualTo("SIMULATION");
            assertThat(mode.body().path("realOperationsEnabled").asBoolean()).isFalse();
            for (HttpMethod method : List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
                assertThat(call(method, "/api/v1/simulation/mode", session.token(),
                        Map.of("mode", "PRODUCTION")).status()).isGreaterThanOrEqualTo(400);
            }
        }
    }

    @Test
    void laBaseRechazaCualquierRegistroRealYCobrarODevolverNoTocaLaPasarela() {
        Session admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = createLoan(admin, client(), null);
        long payment = pay(operator, loan, "300", UUID.randomUUID()).body().path("paymentId").asLong();
        long id = call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments", operator.token(),
                Map.of("type", "PAYMENT_REFUND", "paymentId", payment, "amount", 100, "reason", "ejemplo"))
                .body().path("id").asLong();
        call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments/" + id + "/authorize", admin.token(), Map.of("cashDeliveredBy", "OFFICE"));
        assertThat(call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments/" + id + "/execute",
                operator.token(), Map.of("reference", "ejemplo")).status()).isEqualTo(200);

        verifyNoInteractions(gateway);
        assertThatThrownBy(() -> jdbc.update("UPDATE loans SET simulated = FALSE WHERE id = ?", loan))
                .hasMessageContaining("loans_only_simulated");
        assertThatThrownBy(() -> jdbc.update("UPDATE payments SET simulated = FALSE WHERE id = ?", payment))
                .hasMessageContaining("payments_only_simulated");
    }

    @Test
    void condonarMoraExigeAutorizacionYNoCuentaComoDineroRecibido() {
        Session admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = createLoan(admin, client(), null);
        jdbc.update("UPDATE payment_schedules SET due_date = due_date - 30 WHERE loan_id = ?", loan);
        jdbc.update("UPDATE loans SET next_payment_date = next_payment_date - 30 WHERE id = ?", loan);
        BigDecimal moratory = call(HttpMethod.PUT, "/api/v1/loans/" + loan + "/moratory-terms", admin.token(),
                Map.of("rate", 36, "ratePeriod", "ANNUAL", "dayBasis", 360, "rounding", "HALF_UP",
                        "accrualStart", LocalDate.now().minusYears(1).toString(), "contractReference", "ejemplo"))
                .body().path("moratoryDue").decimalValue();
        Map<String, Object> waiver = Map.of("type", "MORATORY_WAIVER", "amount", moratory, "reason", "ejemplo");

        long id = call(HttpMethod.POST, "/api/v1/loans/" + loan + "/adjustments", operator.token(), waiver)
                .body().path("id").asLong();
        String action = "/api/v1/loans/" + loan + "/adjustments/" + id;
        assertThat(call(HttpMethod.POST, action + "/execute", operator.token(), Map.of("reference", "x")).status())
                .isEqualTo(422);
        call(HttpMethod.POST, action + "/authorize", admin.token(), null);
        assertThat(call(HttpMethod.POST, action + "/execute", operator.token(), Map.of("reference", "acta")).status())
                .isEqualTo(200);

        JsonNode finance = call(HttpMethod.GET, "/api/v1/loans/" + loan + "/finance", admin.token(), null).body();
        assertThat(finance.path("moratoryDue").decimalValue()).isEqualByComparingTo("0");
        assertThat(finance.path("balance").decimalValue()).isEqualByComparingTo("1200"); // no perdona capital
        assertThat(call(HttpMethod.GET, "/api/v1/loans/" + loan + "/reconciliation", admin.token(), null)
                .body().path("matches").asBoolean()).isTrue();
    }

    @Test
    void elDashboardSeparaLoSimuladoDeLasEstimacionesConSuDesglose() {
        Session admin = login(User.UserRole.ADMIN);
        Session collector = login(User.UserRole.COBRADOR);
        long loan = createLoan(admin, client(), collector.user());
        pay(collector, loan, "300", UUID.randomUUID());
        String name = "Gasto de ejemplo " + UUID.randomUUID();
        assertThat(call(HttpMethod.POST, "/api/v1/simulation/expenses", admin.token(),
                Map.of("name", name, "category", "NEGOCIO", "monthlyAmount", 300)).status()).isEqualTo(201);
        String today = LocalDate.now().toString();
        String period = "from=" + today + "&to=" + today;

        JsonNode mine = call(HttpMethod.GET, "/api/v1/simulation/dashboard?" + period + "&collectorId="
                + collector.user().getId(), admin.token(), null).body();
        assertThat(total(mine, "capitalPrestado")).isEqualByComparingTo("1000");
        assertThat(total(mine, "pagosSimulados")).isEqualByComparingTo("300");
        assertThat(total(mine, "interesesCobrados")).isPositive();
        assertThat(total(mine, "capitalRecuperado")).isPositive();
        assertThat(total(mine, "capitalPendiente")).isLessThan(new BigDecimal("1000"));
        assertThat(mine.path("real").path("enabled").asBoolean()).isFalse();
        assertThat(mine.toString()).doesNotContain("rentabilidadEstimada");

        JsonNode all = call(HttpMethod.GET, "/api/v1/simulation/dashboard?" + period, admin.token(), null).body();
        assertThat(indicator(all, "gastosNegocio").path("nature").asText()).isEqualTo("ESTIMACION");
        assertThat(indicator(all, "gastosNegocio").path("lines").toString()).contains(name);
        assertThat(total(all, "rentabilidadEstimada"))
                .isEqualByComparingTo(total(all, "interesesCobrados").subtract(total(all, "gastosNegocio")));

        for (Session other : List.of(collector, login(User.UserRole.OPERADOR))) {
            assertThat(call(HttpMethod.GET, "/api/v1/simulation/dashboard", other.token(), null).status())
                    .isEqualTo(403);
        }
    }

    @Test
    void compararOfertasEsUnaEstimacionConLosSupuestosQueDaQuienConsulta() {
        Session admin = login(User.UserRole.ADMIN);
        long before = jdbc.queryForObject("SELECT COUNT(*) FROM loans", Long.class);
        String start = LocalDate.of(2027, 1, 31).toString();
        Map<String, Object> request = Map.of(
                "offers", List.of(
                        Map.of("principal", 1000, "interestRate", 20, "frequency", "WEEKLY", "installments", 4, "interestMethod", "FLAT",
                                "startDate", start),
                        Map.of("principal", 1000, "interestRate", 20, "frequency", "MONTHLY", "installments", 4, "interestMethod", "FLAT",
                                "startDate", start)),
                "scenarios", List.of(Map.of("name", "Normal", "uncollectedPercent", 10, "operatingCost", 50,
                        "delayDays", 5)),
                "moratory", Map.of("rate", 36, "ratePeriod", "ANNUAL", "dayBasis", 360, "rounding", "HALF_UP"));

        Response response = call(HttpMethod.POST, "/api/v1/simulation/loans", admin.token(), request);

        assertThat(response.status()).as(response.body().toString()).isEqualTo(200);
        assertThat(response.body().path("nature").asText()).isEqualTo("ESTIMACION");
        JsonNode outcome = response.body().path("offers").path(0).path("scenarios").path(0);
        assertThat(outcome.path("expectedCollected").decimalValue()).isEqualByComparingTo("1080");
        assertThat(outcome.path("expectedLoss").decimalValue()).isEqualByComparingTo("120");
        assertThat(outcome.path("moratoryIncome").decimalValue()).isEqualByComparingTo("4.50");
        assertThat(outcome.path("estimatedResult").decimalValue()).isEqualByComparingTo("34.50");
        // Mensual desde el 31 de enero: cada mes se cuenta desde el inicio (febrero no recorre a los demás)
        JsonNode monthly = response.body().path("offers").path(1).path("schedule");
        assertThat(monthly.path(2).path("dueDate").asText()).isEqualTo("2027-03-31");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM loans", Long.class)).isEqualTo(before);
    }

    @Test
    void lasCuotasPosterioresAlRefinanciamientoNoCuentanComoInteresCalculado() {
        Session admin = login(User.UserRole.ADMIN);
        Session collector = login(User.UserRole.COBRADOR);
        long loan = createLoan(admin, client(), collector.user());
        assertThat(call(HttpMethod.POST, "/api/v1/loans/" + loan + "/refinance", admin.token(), null).status())
                .isBetween(200, 201);
        // Simula que el refinanciamiento fue hace 10 días y que una cuota vieja venció después
        jdbc.update("UPDATE loans SET rollover_date = CURRENT_DATE - 10 WHERE previous_loan_id = ?", loan);
        jdbc.update("UPDATE payment_schedules SET due_date = CURRENT_DATE - 5 WHERE loan_id = ?", loan);
        String url = "/api/v1/simulation/dashboard?from=" + LocalDate.now().minusDays(30) + "&to=" + LocalDate.now()
                + "&collectorId=" + collector.user().getId();

        // El préstamo nuevo sí aporta su cuota de hoy: se revisan solo las líneas del refinanciado
        String old = jdbc.queryForObject("SELECT loan_code FROM loans WHERE id = ?", String.class, loan);
        assertThat(indicator(call(HttpMethod.GET, url, admin.token(), null).body(), "interesesCalculados")
                .path("lines").findValuesAsText("reference")).doesNotContain(old);

        jdbc.update("UPDATE payment_schedules SET due_date = CURRENT_DATE - 15 WHERE loan_id = ?", loan);
        assertThat(indicator(call(HttpMethod.GET, url, admin.token(), null).body(), "interesesCalculados")
                .path("lines").findValuesAsText("reference")).contains(old);
    }

    @Test
    void seCreanPrestamosQuincenalesYMensuales() {
        Session admin = login(User.UserRole.ADMIN);
        for (String frequency : List.of("BIWEEKLY", "MONTHLY")) {
            var request = loanRequest(client(), null);
            request.put("frequency", frequency);
            Response created = call(HttpMethod.POST, "/api/v1/loans", admin.token(), request);

            assertThat(created.status()).as(created.body().toString()).isEqualTo(201);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_schedules WHERE loan_id = ?", Integer.class,
                    created.body().path("id").asLong())).isEqualTo(7);
        }
    }

    private static JsonNode indicator(JsonNode board, String key) {
        for (JsonNode indicator : board.path("indicators")) {
            if (indicator.path("key").asText().equals(key)) {
                return indicator;
            }
        }
        throw new AssertionError("Falta el indicador " + key + ": " + board);
    }

    private static BigDecimal total(JsonNode board, String key) {
        return indicator(board, key).path("total").decimalValue();
    }
}
