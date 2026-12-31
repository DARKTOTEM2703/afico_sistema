package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Saldo para liquidar hoy: la misma cuenta al liquidar y al refinanciar, sin cobrar interés no generado. */
class LiquidacionTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    private Session admin;

    @AfterEach
    void regresaLaFechaReal() {
        if (admin != null) {
            call(HttpMethod.DELETE, "/api/v1/simulation/date", admin.token(), null);
        }
    }

    @Test
    void refinanciarElMismoDiaNaceConElCapitalYRegistraLoQueNoSeCobro() {
        admin = login(User.UserRole.ADMIN);
        long loan = amortized(24);

        Response renewed = call(HttpMethod.POST, url(loan, "/refinance"), admin.token(), null);

        assertThat(renewed.status()).as(renewed.body().toString()).isEqualTo(201);
        assertThat(renewed.body().path("amount").decimalValue()).isEqualByComparingTo("10000.00");
        assertThat(renewed.body().path("totalAmount").decimalValue()).isEqualByComparingTo("11347.15");
        JsonNode old = get(url(loan, "/statement"));
        assertThat(number(old, "interestNotCharged")).isEqualByComparingTo("1347.15");
        JsonNode settlement = old.path("settlements").path(0);
        assertThat(settlement.path("kind").asText()).isEqualTo("REFINANCE");
        assertThat(number(settlement, "amount")).isEqualByComparingTo("10000");
        assertThat(settlement.path("newLoanId").asLong()).isEqualTo(renewed.body().path("id").asLong());
    }

    @Test
    void elInteresYaGeneradoNoSePerdona() {
        admin = login(User.UserRole.ADMIN);
        long loan = amortized(36); // primera cuota: 300 de interés
        moveDate(due(loan, 0));

        JsonNode quote = get(url(loan, "/payoff"));

        assertThat(number(quote, "principal")).isEqualByComparingTo("10000");
        assertThat(number(quote, "interestOverdue")).isEqualByComparingTo("300");
        assertThat(number(quote, "interestCurrent")).isEqualByComparingTo("0");
        assertThat(number(quote, "amount")).isEqualByComparingTo("10300");
        Response renewed = call(HttpMethod.POST, url(loan, "/refinance"), admin.token(), null);
        assertThat(renewed.body().path("amount").decimalValue()).isEqualByComparingTo("10300");
    }

    @Test
    void elPeriodoEnCursoSeCobraPorDiasYLiquidarHoyDejaElPrestamoEnCero() {
        admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = amortized(24);
        long period = ChronoUnit.DAYS.between(LocalDate.now(), due(loan, 0));
        moveDate(LocalDate.now().plusDays(10));
        BigDecimal generated = new BigDecimal("200").multiply(BigDecimal.TEN)
                .divide(BigDecimal.valueOf(period), 2, RoundingMode.HALF_UP);
        BigDecimal expected = new BigDecimal("10000").add(generated);

        JsonNode quote = get(url(loan, "/payoff"));
        assertThat(number(quote, "interestCurrent")).isEqualByComparingTo(generated);
        assertThat(number(quote, "amount")).isEqualByComparingTo(expected);
        assertThat(number(quote, "interestNotCharged")).isEqualByComparingTo(new BigDecimal("1347.15").subtract(generated));

        Map<String, Object> request = payoff(expected.subtract(BigDecimal.ONE));
        assertThat(call(HttpMethod.POST, url(loan, "/payoff"), operator.token(), request).status()).isEqualTo(422);
        request = payoff(expected);
        assertThat(call(HttpMethod.POST, url(loan, "/payoff"), login(User.UserRole.COBRADOR).token(), request).status())
                .isEqualTo(403);
        Response paid = call(HttpMethod.POST, url(loan, "/payoff"), operator.token(), request);

        assertThat(paid.status()).as(paid.body().toString()).isEqualTo(200);
        assertThat(paid.body().path("loanStatus").asText()).isEqualTo("PAID");
        assertThat(paid.body().path("newBalance").decimalValue()).isEqualByComparingTo("0");
        assertThat(call(HttpMethod.POST, url(loan, "/payoff"), operator.token(), request).body().path("duplicate")
                .asBoolean()).isTrue();
        JsonNode statement = get(url(loan, "/statement"));
        assertThat(number(statement, "paid")).isEqualByComparingTo(expected);
        assertThat(number(statement, "totalPayable")).isEqualByComparingTo(expected);
        assertThat(number(statement, "interestNotCharged")).isEqualByComparingTo(new BigDecimal("1347.15").subtract(generated));
        assertThat(statement.path("settlements").path(0).path("kind").asText()).isEqualTo("PAYOFF");
        assertReconciled(loan);
        assertThat(jdbc.queryForObject("SELECT SUM(expected_amount) FROM payment_schedules WHERE loan_id = ?",
                BigDecimal.class, loan)).isEqualByComparingTo("11347.15"); // lo pactado no se reescribe
    }

    @Test
    void elSaldoAFavorSeDescuentaYDevolverElPagoVuelveACobrarElInteres() {
        admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = amortized(24);
        assertThat(pay(operator, loan, "400", UUID.randomUUID()).status()).isEqualTo(201); // adelantado

        JsonNode quote = get(url(loan, "/payoff"));
        assertThat(number(quote, "credit")).isEqualByComparingTo("400");
        assertThat(number(quote, "amount")).isEqualByComparingTo("9600");
        BigDecimal balanceBefore = balance(admin, loan);
        Response paid = call(HttpMethod.POST, url(loan, "/payoff"), operator.token(), payoff(new BigDecimal("9600")));
        assertThat(paid.body().path("loanStatus").asText()).isEqualTo("PAID");
        assertReconciled(loan);

        Map<String, Object> refund = Map.of("type", "PAYMENT_REFUND", "paymentId", paid.body().path("paymentId").asLong(),
                "amount", 9600, "reason", "Registrado por error");
        long id = call(HttpMethod.POST, url(loan, "/adjustments"), operator.token(), refund).body().path("id").asLong();
        call(HttpMethod.POST, url(loan, "/adjustments/" + id + "/authorize"), admin.token(), null);
        assertThat(call(HttpMethod.POST, url(loan, "/adjustments/" + id + "/execute"), operator.token(),
                Map.of("reference", "comprobante")).status()).isEqualTo(200);

        JsonNode after = get(url(loan, "/statement"));
        assertThat(number(after, "interestNotCharged")).isEqualByComparingTo("0");
        assertThat(after.path("settlements")).isEmpty(); // anulada
        assertThat(balance(admin, loan)).isEqualByComparingTo(balanceBefore);
        assertReconciled(loan);
    }

    @Test
    void laMoraPendienteEntraEnElSaldoParaLiquidarYAlRefinanciar() {
        admin = login(User.UserRole.ADMIN);
        long loan = amortized(24);
        long other = amortized(24);
        for (long id : new long[] {loan, other}) {
            assertThat(call(HttpMethod.PUT, url(id, "/moratory-terms"), admin.token(), Map.of("rate", 36,
                    "ratePeriod", "ANNUAL", "dayBasis", 360, "rounding", "HALF_UP", "accrualStart",
                    LocalDate.now().toString(), "contractReference", "ejemplo")).status()).isEqualTo(200);
        }
        moveDate(due(loan, 0).plusDays(10));

        JsonNode quote = get(url(loan, "/payoff"));
        assertThat(number(quote, "moratory")).isEqualByComparingTo("7.46"); // 745.60 × 0.1 % × 10 días
        assertThat(number(quote, "amount")).isEqualByComparingTo(number(quote, "principal")
                .add(number(quote, "interestOverdue")).add(number(quote, "interestCurrent"))
                .add(number(quote, "moratory")));
        Response paid = call(HttpMethod.POST, url(loan, "/payoff"), admin.token(), payoff(number(quote, "amount")));
        assertThat(paid.body().path("loanStatus").asText()).isEqualTo("PAID");
        JsonNode detail = get(url(loan, "/payments/" + paid.body().path("paymentId").asLong() + "/detail"));
        assertThat(number(detail, "toMoratory")).isEqualByComparingTo("7.46");
        assertReconciled(loan);

        BigDecimal owed = number(get(url(other, "/payoff")), "amount");
        Response renewed = call(HttpMethod.POST, url(other, "/refinance"), admin.token(), null);
        assertThat(renewed.status()).as(renewed.body().toString()).isEqualTo(201);
        assertThat(renewed.body().path("amount").decimalValue()).isEqualByComparingTo(owed);
    }

    @Test
    void elCargoFijoNoCambia() {
        admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);

        assertThat(call(HttpMethod.GET, url(loan, "/payoff"), admin.token(), null).status()).isEqualTo(422);
        assertThat(call(HttpMethod.POST, url(loan, "/refinance"), admin.token(), null).body().path("amount")
                .decimalValue()).isEqualByComparingTo("1200"); // como siempre: el saldo registrado
    }

    private long amortized(int rate) {
        Map<String, Object> request = new HashMap<>(Map.of("clientId", client().getId().toString(),
                "principalAmount", 10000, "interestRate", rate, "frequency", "MONTHLY", "termMonths", 12));
        Response response = call(HttpMethod.POST, "/api/v1/loans", admin.token(), request);
        assertThat(response.status()).as(response.body().toString()).isEqualTo(201);
        return response.body().path("id").asLong();
    }

    private static Map<String, Object> payoff(BigDecimal amount) {
        return Map.of("amount", amount, "paymentMethod", "CASH", "temporaryId", UUID.randomUUID());
    }

    private static String url(long loan, String suffix) {
        return "/api/v1/loans/" + loan + suffix;
    }

    private JsonNode get(String url) {
        Response response = call(HttpMethod.GET, url, admin.token(), null);
        assertThat(response.status()).as(response.body().toString()).isEqualTo(200);
        return response.body();
    }

    private LocalDate due(long loan, int row) {
        return LocalDate.parse(get(url(loan, "/schedule")).path(row).path("dueDate").asText());
    }

    private void moveDate(LocalDate date) {
        assertThat(call(HttpMethod.PUT, "/api/v1/simulation/date", admin.token(), Map.of("date", date.toString()))
                .status()).isEqualTo(200);
    }

    private void assertReconciled(long loan) {
        JsonNode result = get(url(loan, "/reconciliation"));
        assertThat(result.path("matches").asBoolean()).as(result.toString()).isTrue();
    }

    private static BigDecimal number(JsonNode node, String field) {
        return node.path(field).decimalValue();
    }
}
