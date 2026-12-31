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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Cuota fija sobre saldos, vencidos visibles, fecha simulada, semáforo y origen de cada importe. */
class MotorFinancieroTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    /** La fecha simulada y los rangos son globales: cada prueba deja todo como estaba. */
    @AfterEach
    void restaurar() {
        jdbc.update("DELETE FROM simulation_date_changes");
        jdbc.update("DELETE FROM delinquency_ranges");
    }

    /** Primer pago de un préstamo mensual sobre saldos por omisión: un mes después (sin caer en domingo). */
    private static LocalDate nextMonth() {
        LocalDate date = LocalDate.now().plusMonths(1);
        return date.getDayOfWeek() == DayOfWeek.SUNDAY ? date.plusDays(1) : date;
    }

    private LocalDate due(Session session, long loan, int row) {
        return LocalDate.parse(get(session, "/api/v1/loans/" + loan + "/schedule").path(row).path("dueDate").asText());
    }

    private Map<String, Object> amortized(int principal, int rate, int months, LocalDate start) {
        return new HashMap<>(Map.of("clientId", client().getId().toString(), "principalAmount", principal,
                "interestRate", rate, "frequency", "MONTHLY", "termMonths", months, "startDate", start.toString()));
    }

    private long create(Session office, Map<String, Object> request) {
        Response response = call(HttpMethod.POST, "/api/v1/loans", office.token(), request);
        assertThat(response.status()).as(response.body().toString()).isEqualTo(201);
        return response.body().path("id").asLong();
    }

    private JsonNode get(Session session, String url) {
        Response response = call(HttpMethod.GET, url, session.token(), null);
        assertThat(response.status()).as(url + " " + response.body()).isEqualTo(200);
        return response.body();
    }

    private void moveDate(Session admin, LocalDate date) {
        Response response = call(HttpMethod.PUT, "/api/v1/simulation/date", admin.token(),
                Map.of("date", date.toString()));
        assertThat(response.status()).as(response.body().toString()).isEqualTo(200);
    }

    private static BigDecimal number(JsonNode node, String field) {
        assertThat(node.has(field)).as(field + " en " + node).isTrue();
        return node.path(field).decimalValue();
    }

    private static List<String> ids(JsonNode rows) {
        return rows.findValuesAsText("loanId");
    }

    @Test
    void laVistaPreviaYElAltaDanLoMismoYPorOmisionEsSobreSaldos() {
        Session office = login(User.UserRole.OPERADOR);
        JsonNode quote = call(HttpMethod.POST, "/api/v1/loans/preview", office.token(), Map.of("principalAmount",
                10000, "interestRate", 24, "frequency", "MONTHLY", "termMonths", 12)).body();

        assertThat(number(quote, "installmentAmount")).isEqualByComparingTo("945.60");
        assertThat(number(quote, "totalInterest")).isEqualByComparingTo("1347.15");
        assertThat(number(quote, "totalPayable")).isEqualByComparingTo("11347.15");
        assertThat(quote.path("interestMethod").asText()).isEqualTo("AMORTIZED");

        long loan = create(office, amortized(10000, 24, 12, LocalDate.now().plusMonths(1)));
        JsonNode view = get(office, "/api/v1/loans/" + loan);
        assertThat(view.path("interestMethod").asText()).isEqualTo("AMORTIZED");
        assertThat(view.path("termMonths").asInt()).isEqualTo(12);
        assertThat(number(view, "totalAmount")).isEqualByComparingTo("11347.15");
        assertThat(number(view, "paymentAmount")).isEqualByComparingTo("945.60");
        assertThat(jdbc.queryForObject("SELECT SUM(principal_amount) FROM payment_schedules WHERE loan_id = ?",
                BigDecimal.class, loan)).isEqualByComparingTo("10000");

        JsonNode statement = get(office, "/api/v1/loans/" + loan + "/statement");
        assertThat(statement.path("methodExplanation").asText()).contains("2% (24% anual entre 12 periodos)");
    }

    @Test
    void sobreSaldosElPrimerPagoEsUnPeriodoDespuesYNuncaElMismoDia() {
        Session admin = login(User.UserRole.ADMIN);
        String today = LocalDate.now().toString();
        Map<String, Object> terms = new HashMap<>(Map.of("principalAmount", 10000, "interestRate", 24,
                "frequency", "MONTHLY", "termMonths", 12));
        assertThat(call(HttpMethod.POST, "/api/v1/loans/preview", admin.token(), terms).body().path("firstDueDate")
                .asText()).isEqualTo(nextMonth().toString());
        terms.put("startDate", today);
        assertThat(call(HttpMethod.POST, "/api/v1/loans/preview", admin.token(), terms).status()).isEqualTo(422);

        Map<String, Object> request = amortized(10000, 24, 12, LocalDate.now());
        assertThat(call(HttpMethod.POST, "/api/v1/loans", admin.token(), request).status()).isEqualTo(422);
        request.remove("startDate");
        assertThat(due(admin, create(admin, request), 0)).isEqualTo(nextMonth());

        // El comparador sigue la misma regla
        Map<String, Object> offer = Map.of("offers", List.of(Map.of("principal", 10000, "interestRate", 24,
                "frequency", "MONTHLY", "termMonths", 12, "startDate", today)),
                "scenarios", List.of(Map.of("name", "Normal", "uncollectedPercent", 0, "operatingCost", 0,
                        "delayDays", 0)));
        assertThat(call(HttpMethod.POST, "/api/v1/simulation/loans", admin.token(), offer).status()).isEqualTo(422);

        // Cargo fijo: se sigue aceptando el mismo día, se sigue exigiendo la fecha y al refinanciar no cambia
        long flat = createLoan(admin, client(), null);
        request.put("interestMethod", "FLAT");
        assertThat(call(HttpMethod.POST, "/api/v1/loans", admin.token(), request).status()).isEqualTo(400);
        long renewed = call(HttpMethod.POST, "/api/v1/loans/" + flat + "/refinance", admin.token(), null).body()
                .path("id").asLong();
        assertThat(due(admin, renewed, 0)).isBeforeOrEqualTo(LocalDate.now().plusDays(1)); // hoy, o lunes
    }

    @Test
    void elPagoSeRepartePrimeroEnLaCuotaMasAntigua() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = create(admin, amortized(10000, 24, 12, LocalDate.now().plusMonths(1)));
        moveDate(admin, due(admin, loan, 1).plusDays(1)); // dos cuotas vencidas

        assertThat(pay(admin, loan, "1145.60", UUID.randomUUID()).status()).isEqualTo(201);

        JsonNode rows = get(admin, "/api/v1/loans/" + loan + "/schedule");
        assertThat(rows.path(0).path("status").asText()).isEqualTo("PAID");
        assertThat(number(rows.path(1), "paidAmount")).isEqualByComparingTo("200");
        assertThat(number(rows.path(2), "paidAmount")).isEqualByComparingTo("0");
        // En la segunda cuota el interés ordinario se cubre antes que el capital
        JsonNode statement = get(admin, "/api/v1/loans/" + loan + "/statement");
        assertThat(number(statement, "interestPaid")).isEqualByComparingTo(
                number(rows.path(0), "interest").add(number(rows.path(1), "interest")));
    }

    @Test
    void losPrestamosMarcadosComoVencidosSalenEnElResumenYEnLaRuta() {
        Session admin = login(User.UserRole.ADMIN);
        Session collector = login(User.UserRole.COBRADOR);
        long overdue = createLoan(admin, client(), collector.user());
        long defaulted = createLoan(admin, client(), collector.user());
        long legacy = createLoan(admin, client(), collector.user());
        jdbc.update("UPDATE loans SET status = 'OVERDUE' WHERE id = ?", overdue);
        jdbc.update("UPDATE loans SET status = 'DEFAULTED', next_payment_date = next_payment_date - 40 "
                + "WHERE id = ?", defaulted);
        // Como los de producción: sin calendario, sin próxima fecha y ya pasado su vencimiento
        jdbc.update("DELETE FROM payment_schedules WHERE loan_id = ?", legacy);
        jdbc.update("UPDATE loans SET status = 'OVERDUE', next_payment_date = NULL, due_date = ? WHERE id = ?",
                LocalDate.now().minusDays(12), legacy);

        JsonNode route = get(collector, "/api/v1/loans/route");
        assertThat(ids(route)).containsExactlyInAnyOrder("" + overdue, "" + defaulted, "" + legacy);
        for (JsonNode stop : route) {
            if (stop.path("loanId").asLong() == legacy) {
                assertThat(stop.path("daysOverdue").asInt()).isEqualTo(12);
                assertThat(number(stop, "amountDue")).isEqualByComparingTo("1200"); // venció todo
            }
        }
        JsonNode dashboard = get(admin, "/api/v1/loans/dashboard");
        assertThat(ids(dashboard.path("semaforo").path("late")))
                .contains("" + overdue, "" + defaulted, "" + legacy);
        assertThat(dashboard.path("morosos").asInt()).isGreaterThanOrEqualTo(3);
        assertThat(get(admin, "/api/v1/loans?overdue=true&size=200").findValuesAsText("id"))
                .contains("" + overdue, "" + defaulted, "" + legacy);
        assertThat(get(admin, "/api/v1/loans/" + legacy + "/statement").has("overdueTotal")).isFalse();
    }

    @Test
    void soloElAdministradorMueveLaFechaYNoAfectaSesionesNiAuditoria() {
        Session admin = login(User.UserRole.ADMIN);
        Map<String, Object> later = Map.of("date", LocalDate.now().plusDays(400).toString());
        for (User.UserRole role : List.of(User.UserRole.GERENTE, User.UserRole.OPERADOR, User.UserRole.COBRADOR)) {
            assertThat(call(HttpMethod.PUT, "/api/v1/simulation/date", login(role).token(), later).status())
                    .isEqualTo(403);
        }
        assertThat(call(HttpMethod.PUT, "/api/v1/simulation/date", admin.token(),
                Map.of("date", LocalDate.now().minusDays(1).toString())).status()).isEqualTo(422);

        moveDate(admin, LocalDate.now().plusDays(400));

        // La sesión abierta, su renovación y un inicio nuevo siguen con el reloj real
        assertThat(get(admin, "/api/v1/simulation/mode").path("businessDate").asText())
                .isEqualTo(LocalDate.now().plusDays(400).toString());
        assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh", null,
                Map.of("refreshToken", admin.refreshToken())).status()).isEqualTo(200);
        login(User.UserRole.OPERADOR);
        // El primer pago no puede quedar en el pasado de la fecha de negocio
        assertThat(call(HttpMethod.POST, "/api/v1/loans", admin.token(), amortized(1000, 24, 3, LocalDate.now()))
                .status()).isEqualTo(422);
        long loan = create(admin, amortized(1000, 24, 3, LocalDate.now().plusDays(400).plusMonths(1)));
        assertThat(pay(admin, loan, "100", UUID.randomUUID()).status()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT created_at::date FROM loans WHERE id = ?", LocalDate.class, loan))
                .isEqualTo(LocalDate.now());
        assertThat(jdbc.queryForObject("SELECT created_at::date FROM payments WHERE loan_id = ?", LocalDate.class,
                loan)).isEqualTo(LocalDate.now());
        assertThat(jdbc.queryForObject("SELECT payment_date::date FROM payments WHERE loan_id = ?", LocalDate.class,
                loan)).isEqualTo(LocalDate.now().plusDays(400));
    }

    @Test
    void adelantarLaFechaGeneraAtrasoConSuDesgloseYRegresarLoDeshace() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = create(admin, amortized(10000, 24, 12, LocalDate.now().plusMonths(1)));
        assertThat(call(HttpMethod.PUT, "/api/v1/loans/" + loan + "/moratory-terms", admin.token(), Map.of("rate",
                36, "ratePeriod", "ANNUAL", "dayBasis", 360, "rounding", "HALF_UP", "accrualStart",
                LocalDate.now().toString(), "contractReference", "ejemplo")).status()).isEqualTo(200);

        moveDate(admin, due(admin, loan, 0).plusDays(45));

        JsonNode late = get(admin, "/api/v1/loans/" + loan + "/statement");
        assertThat(late.path("level").asText()).isEqualTo("PROLONGADO");
        assertThat(late.path("daysOverdue").asInt()).isEqualTo(45);
        assertThat(late.path("overdueInstallments")).hasSize(2);
        assertThat(number(late, "moratoryDue")).isPositive();
        assertThat(number(late, "overdueTotal")).isEqualByComparingTo(number(late, "overduePrincipal")
                .add(number(late, "interestOverdue")).add(number(late, "moratoryDue")));
        assertThat(number(late, "overduePrincipal").add(number(late, "interestOverdue")))
                .isEqualByComparingTo("1891.20"); // dos cuotas de 945.60

        assertThat(call(HttpMethod.DELETE, "/api/v1/simulation/date", admin.token(), null).status()).isEqualTo(200);

        JsonNode now = get(admin, "/api/v1/loans/" + loan + "/statement");
        assertThat(now.path("level").asText()).isEqualTo("AL_CORRIENTE");
        assertThat(number(now, "moratoryDue")).isEqualByComparingTo("0");
        assertThat(number(now, "overdueTotal")).isEqualByComparingTo("0");
        assertThat(get(admin, "/api/v1/loans/" + loan + "/reconciliation").path("matches").asBoolean()).isTrue();
    }

    @Test
    void unPagoHechoEnLaFechaSimuladaSeConservaAlRegresar() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = create(admin, amortized(10000, 24, 12, LocalDate.now().plusMonths(1)));
        moveDate(admin, due(admin, loan, 0).plusDays(45));
        assertThat(pay(admin, loan, "100", UUID.randomUUID()).status()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT payment_status FROM loans WHERE id = ?", String.class, loan))
                .isEqualTo("PROLONGADO");

        Response back = call(HttpMethod.DELETE, "/api/v1/simulation/date", admin.token(), null);

        assertThat(back.body().path("futurePayments").asLong()).isPositive();
        JsonNode view = get(admin, "/api/v1/loans/" + loan);
        assertThat(view.path("paymentStatus").asText()).isEqualTo("AL_CORRIENTE");
        assertThat(number(view, "balance")).isEqualByComparingTo("11247.15");
        assertThat(get(admin, "/api/v1/loans/" + loan + "/reconciliation").path("matches").asBoolean()).isTrue();
    }

    @Test
    void regresarDevuelveElAdelantoAplicadoAlAvanzarYConservaLosPagos() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = create(admin, amortized(10000, 24, 12, LocalDate.now().plusMonths(1)));
        long passed = ChronoUnit.DAYS.between(LocalDate.now(), due(admin, loan, 0));
        jdbc.update("UPDATE payment_schedules SET due_date = due_date - ? WHERE loan_id = ?", (int) passed, loan);
        jdbc.update("UPDATE loans SET next_payment_date = ?, start_date = ? WHERE id = ?", LocalDate.now(),
                LocalDate.now(), loan);
        assertThat(pay(admin, loan, "1045.60", UUID.randomUUID()).status()).isEqualTo(201); // $100 adelantados
        BigDecimal balance = balance(admin, loan);

        moveDate(admin, due(admin, loan, 1).plusDays(1));
        assertThat(number(get(admin, "/api/v1/loans/" + loan), "creditBalance")).isEqualByComparingTo("0");
        call(HttpMethod.DELETE, "/api/v1/simulation/date", admin.token(), null);

        JsonNode view = get(admin, "/api/v1/loans/" + loan);
        assertThat(number(view, "creditBalance")).isEqualByComparingTo("100");
        assertThat(number(view, "balance")).isEqualByComparingTo(balance);
        JsonNode rows = get(admin, "/api/v1/loans/" + loan + "/schedule");
        assertThat(number(rows.path(0), "paidAmount")).isEqualByComparingTo("945.60");
        assertThat(number(rows.path(1), "paidAmount")).isEqualByComparingTo("0");
        assertThat(get(admin, "/api/v1/loans/" + loan + "/reconciliation").path("matches").asBoolean()).isTrue();
    }

    @Test
    void losRangosDelSemaforoLosCambiaSoloElAdministrador() {
        Session admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = createLoan(admin, client(), null);
        jdbc.update("UPDATE loans SET next_payment_date = ? WHERE id = ?", LocalDate.now().minusDays(5), loan);
        assertThat(get(operator, "/api/v1/loans/" + loan).path("paymentStatus").asText()).isEqualTo("ATRASADO");
        Map<String, Object> ranges = Map.of("recentMaxDays", 3, "followUpMaxDays", 10);

        assertThat(call(HttpMethod.PUT, "/api/v1/loans/delinquency-ranges", operator.token(), ranges).status())
                .isEqualTo(403);
        assertThat(call(HttpMethod.PUT, "/api/v1/loans/delinquency-ranges", admin.token(),
                Map.of("recentMaxDays", 9, "followUpMaxDays", 9)).status()).isEqualTo(422);
        assertThat(call(HttpMethod.PUT, "/api/v1/loans/delinquency-ranges", admin.token(), ranges).status())
                .isEqualTo(200);

        assertThat(get(operator, "/api/v1/loans/" + loan).path("paymentStatus").asText())
                .isEqualTo("MUY_ATRASADO");
        // Informativo: cambiar los rangos no cobra nada
        assertThat(number(get(operator, "/api/v1/loans/" + loan), "moratoryDue")).isEqualByComparingTo("0");
    }

    @Test
    void refinanciarConservaElMetodoYElComparadorUsaSaldosPorOmision() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = create(admin, amortized(10000, 24, 12, LocalDate.now().plusMonths(1)));
        Response renewed = call(HttpMethod.POST, "/api/v1/loans/" + loan + "/refinance", admin.token(), null);
        assertThat(renewed.status()).isEqualTo(201);
        assertThat(renewed.body().path("interestMethod").asText()).isEqualTo("AMORTIZED");
        assertThat(due(admin, renewed.body().path("id").asLong(), 0)).isEqualTo(nextMonth());

        JsonNode offer = call(HttpMethod.POST, "/api/v1/simulation/loans", admin.token(), Map.of(
                "offers", List.of(Map.of("principal", 10000, "interestRate", 24, "frequency", "MONTHLY",
                        "termMonths", 12)),
                "scenarios", List.of(Map.of("name", "Normal", "uncollectedPercent", 0, "operatingCost", 0,
                        "delayDays", 0)))).body().path("offers").path(0);
        assertThat(number(offer, "totalInterest")).isEqualByComparingTo("1347.15");
    }
}
