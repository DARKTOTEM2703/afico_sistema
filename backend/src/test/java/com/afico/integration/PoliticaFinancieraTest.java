package com.afico.integration;

import com.afico.application.dto.GatewayPayment;
import com.afico.domain.model.User;
import com.afico.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Política financiera de extremo a extremo sobre PostgreSQL real. Préstamo de ejemplo: $1,000 al 20 %,
 * 7 cuotas diarias, total $1,200. La pasarela está simulada: no hay cargos ni reembolsos reales.
 */
class PoliticaFinancieraTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    // ==================== Saldo a favor ====================

    @Test
    void elExcedenteNoPagaCuotasFuturasYSeAplicaCuandoVencen() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = futureLoan(admin);

        assertThat(pay(admin, loan, "200", UUID.randomUUID()).status()).isEqualTo(201);

        JsonNode view = loan(admin, loan);
        assertThat(view.path("creditBalance").decimalValue()).isEqualByComparingTo("200");
        assertThat(view.path("balance").decimalValue()).isEqualByComparingTo("1000");
        assertThat(paidInSchedule(loan)).isEqualByComparingTo("0");

        passDays(loan, 30); // como si hubiera pasado un mes
        view = loan(admin, loan); // la consulta aplica lo vencido

        assertThat(view.path("creditBalance").decimalValue()).isEqualByComparingTo("0");
        assertThat(view.path("balance").decimalValue()).isEqualByComparingTo("1000"); // no se cuenta dos veces
        assertThat(paidInSchedule(loan)).isEqualByComparingTo("200");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM loan_movements WHERE loan_id = ? AND kind = 'RECEIPT'",
                Integer.class, loan)).isEqualTo(1);
        assertReconciled(admin, loan);
    }

    @Test
    void laVistaPreviaExplicaCadaPesoSinGuardarNada() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = futureLoan(admin);

        Response preview = call(HttpMethod.POST, url(loan, "/payment-preview"), admin.token(), Map.of("amount", 200));

        assertThat(preview.status()).isEqualTo(200);
        assertThat(preview.body().path("toCredit").decimalValue()).isEqualByComparingTo("200");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM loan_movements WHERE loan_id = ?", Integer.class, loan))
                .isZero();
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("1200");
    }

    @Test
    void laAutorizacionDelClienteSeGuardaComoEvidenciaSinCambiarElReparto() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = futureLoan(admin);

        Response saved = call(HttpMethod.PUT, url(loan, "/advance-consent"), admin.token(),
                Map.of("reference", "Escrito de ejemplo, expediente 1"));

        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.body().path("consent").path("reference").asText()).contains("expediente 1");
        assertThat(saved.body().path("legalFigure").asText()).isEqualTo("PENDIENTE");
        pay(admin, loan, "200", UUID.randomUUID());
        assertThat(loan(admin, loan).path("creditBalance").decimalValue()).isEqualByComparingTo("200");
        assertThat(paidInSchedule(loan)).isEqualByComparingTo("0");
    }

    // ==================== Mora ====================

    @Test
    void sinCondicionesDelContratoQuedaPendienteDeRevisionYConEllasSeCobraConSuDetalle() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);
        passDays(loan, 30);

        JsonNode view = loan(admin, loan);
        assertThat(view.path("moratoryReviewPending").asBoolean()).isTrue();
        assertThat(view.path("moratoryDue").decimalValue()).isEqualByComparingTo("0");

        // Falta el redondeo: se guarda, pero no se cobra nada
        Map<String, Object> terms = new HashMap<>(Map.of("rate", 36, "ratePeriod", "ANNUAL", "dayBasis", 360,
                "accrualStart", LocalDate.now().minusYears(1).toString(), "contractReference", "Contrato de ejemplo"));
        Response partial = call(HttpMethod.PUT, url(loan, "/moratory-terms"), admin.token(), terms);
        assertThat(partial.body().path("terms").path("missing").toString()).contains("redondeo");
        assertThat(partial.body().path("moratoryDue").decimalValue()).isEqualByComparingTo("0");

        terms.put("rounding", "HALF_UP");
        BigDecimal moratory = call(HttpMethod.PUT, url(loan, "/moratory-terms"), admin.token(), terms)
                .body().path("moratoryDue").decimalValue();
        assertThat(moratory).isPositive();

        view = loan(admin, loan);
        assertThat(view.path("moratoryReviewPending").asBoolean()).isFalse();
        assertThat(view.path("totalDue").decimalValue()).isEqualByComparingTo(new BigDecimal("1200").add(moratory));

        Response receipt = pay(admin, loan, view.path("totalDue").decimalValue().toPlainString(), UUID.randomUUID());
        assertThat(receipt.status()).as(receipt.body().toString()).isEqualTo(201);
        assertThat(receipt.body().path("loanStatus").asText()).isEqualTo("PAID");

        JsonNode detail = call(HttpMethod.GET, url(loan, "/payments/" + receipt.body().path("paymentId").asLong()
                + "/detail"), admin.token(), null).body();
        assertThat(detail.path("toMoratory").decimalValue()).isEqualByComparingTo(moratory);
        assertThat(detail.path("toPrincipal").decimalValue()).isEqualByComparingTo("1000");
        assertThat(detail.path("toInterest").decimalValue()).isEqualByComparingTo("200");
        JsonNode line = detail.path("moratoryCalculations").path(0);
        assertThat(line.path("rate").decimalValue()).isEqualByComparingTo("36");
        assertThat(line.path("dayBasis").asInt()).isEqualTo(360);
        assertThat(line.path("rounding").asText()).isEqualTo("HALF_UP");
        assertThat(line.path("days").asInt()).isPositive();
        assertThat(line.path("from").asText()).isNotBlank();
        assertThat(line.path("principal").decimalValue()).isPositive();
        assertReconciled(admin, loan);
    }

    // ==================== Préstamos sin calendario (caso de producción) ====================

    @Test
    void unPrestamoSinCalendarioSigueCobrandoSinInventarCuotasNiMora() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = loanWithoutSchedule(admin, "5500", "3000");

        JsonNode view = loan(admin, loan);
        assertThat(view.path("moratoryReviewPending").asBoolean()).isTrue();
        assertThat(view.path("moratoryDue").decimalValue()).isEqualByComparingTo("0");
        String nextPayment = view.path("nextPaymentDate").asText();

        Response receipt = pay(admin, loan, "500", UUID.randomUUID());
        assertThat(receipt.status()).as(receipt.body().toString()).isEqualTo(201);
        assertThat(receipt.body().path("newBalance").decimalValue()).isEqualByComparingTo("2000");
        assertThat(loan(admin, loan).path("nextPaymentDate").asText()).isEqualTo(nextPayment);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_schedules WHERE loan_id = ?", Integer.class, loan))
                .isZero();
        assertThat(pay(admin, loan, "2000.01", UUID.randomUUID()).status()).isEqualTo(422);

        JsonNode detail = call(HttpMethod.GET, url(loan, "/payments/" + receipt.body().path("paymentId").asLong()
                + "/detail"), admin.token(), null).body();
        assertThat(detail.path("toBalance").decimalValue()).isEqualByComparingTo("500");
        assertThat(detail.path("toPrincipal").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void caso18_laConciliacionInformaLoPagadoSinPagoQueLoRespalde() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = loanWithoutSchedule(admin, "5500", "3000");
        pay(admin, loan, "500", UUID.randomUUID());

        JsonNode result = call(HttpMethod.GET, url(loan, "/reconciliation"), admin.token(), null).body();

        assertThat(result.path("matches").asBoolean()).isFalse();
        assertThat(result.path("differences")).hasSize(1);
        JsonNode difference = result.path("differences").path(0);
        assertThat(difference.path("concept").asText()).contains("sin un pago registrado");
        assertThat(difference.path("recorded").decimalValue()).isEqualByComparingTo("3500");
        assertThat(difference.path("expected").decimalValue()).isEqualByComparingTo("500");

        long clean = createLoan(admin, client(), null);
        pay(admin, clean, "300", UUID.randomUUID());
        assertReconciled(admin, clean);
    }

    // ==================== Casos 10 a 14: duplicados, concurrencia y pasarela ====================

    @Test
    void caso10_reenviarUnCobroNoLoDuplica() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);
        UUID operation = UUID.randomUUID();

        pay(admin, loan, "300", operation);
        Response again = pay(admin, loan, "300", operation);

        assertThat(again.body().path("duplicate").asBoolean()).isTrue();
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("900");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM loan_movements WHERE loan_id = ? AND kind = 'RECEIPT'",
                Integer.class, loan)).isEqualTo(1);
    }

    @Test
    void caso11_dosOperadoresAlMismoTiempoNoAplicanDeMas() {
        Session admin = login(User.UserRole.ADMIN);
        Session one = login(User.UserRole.OPERADOR);
        Session two = login(User.UserRole.OPERADOR);
        long loan = createLoan(admin, client(), null);

        List<Integer> statuses = Stream.of(one, two)
                .map(s -> CompletableFuture.supplyAsync(() -> pay(s, loan, "700", UUID.randomUUID()).status()))
                .toList().stream().map(CompletableFuture::join).sorted().toList();

        assertThat(statuses).containsExactly(201, 422);
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("500");
        assertReconciled(admin, loan);
    }

    @Test
    void caso12_13_unCargoAprobadoSeDesglosaYUnoRechazadoNoMueveNada() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);

        notify("101", loan, GatewayPayment.Status.REJECTED, "300", null);
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("1200");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM loan_movements WHERE loan_id = ?", Integer.class, loan))
                .isZero();

        notify("102", loan, GatewayPayment.Status.APPROVED, "1250", null);
        notify("102", loan, GatewayPayment.Status.APPROVED, "1250", null);

        JsonNode view = loan(admin, loan);
        assertThat(view.path("status").asText()).isEqualTo("PAID");
        assertThat(view.path("creditBalance").decimalValue()).isEqualByComparingTo("50"); // la pasarela cobró de más
        assertThat(jdbc.queryForObject("SELECT applied_amount FROM payments WHERE external_reference_id = '102'",
                BigDecimal.class)).isEqualByComparingTo("1200");
        assertReconciled(admin, loan);
    }

    @Test
    void caso14_conUnCargoSinConfirmarNoSeOfreceOtraFormaDeCobrar() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);
        jdbc.update("INSERT INTO idempotent_payments (idempotency_key, loan_id, amount, status, created_at) "
                + "VALUES (?, ?, 300, 'PENDING', now())", UUID.randomUUID().toString(), loan);

        JsonNode result = call(HttpMethod.GET, url(loan, "/reconciliation"), admin.token(), null).body();

        assertThat(result.path("pending").toString()).contains("sin confirmar");
    }

    @Test
    void unPagoDeSandboxQuedaMarcadoComoSimulado() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);
        String id = "171";

        notify(id, loan, GatewayPayment.Status.APPROVED, "100", null);

        Map<String, Object> payment = jdbc.queryForMap(
                "SELECT simulated, notes FROM payments WHERE loan_id = ?", loan);
        assertThat(payment.get("simulated")).isEqualTo(true);
        assertThat((String) payment.get("notes")).contains("sandbox, simulado");
        assertThat(jdbc.queryForObject("SELECT bool_and(simulated) FROM loan_movements WHERE loan_id = ?",
                Boolean.class, loan)).isTrue();
    }

    @Test
    void siUnPrestamoFallaElSaldoAFavorDeLosDemasSeSigueAplicando() {
        Session admin = login(User.UserRole.ADMIN);
        List<Long> ids = Stream.of(1, 2, 3).map(n -> futureLoan(admin)).toList();
        ids.forEach(id -> assertThat(pay(admin, id, "200", UUID.randomUUID()).status()).isEqualTo(201));
        ids.forEach(id -> passDays(id, 30));
        long broken = ids.get(1);
        jdbc.execute("CREATE FUNCTION falla_de_prueba() RETURNS trigger LANGUAGE plpgsql AS "
                + "$$ BEGIN RAISE EXCEPTION 'falla de prueba'; END $$");
        jdbc.execute("CREATE TRIGGER falla_de_prueba BEFORE UPDATE ON payment_schedules FOR EACH ROW "
                + "WHEN (OLD.loan_id = " + broken + ") EXECUTE FUNCTION falla_de_prueba()");
        try {
            loan(admin, ids.get(0)); // cualquier consulta aplica lo vencido

            assertThat(paidInSchedule(ids.get(0))).isEqualByComparingTo("200");
            assertThat(paidInSchedule(ids.get(2))).isEqualByComparingTo("200");
            assertThat(paidInSchedule(broken)).isEqualByComparingTo("0");
        } finally {
            jdbc.execute("DROP TRIGGER falla_de_prueba ON payment_schedules");
            jdbc.execute("DROP FUNCTION falla_de_prueba()");
        }
        loan(admin, broken);
        assertThat(paidInSchedule(broken)).isEqualByComparingTo("200"); // se reintenta solo
    }

    // ==================== Casos 15 y 16: devoluciones ====================

    @Test
    void caso15_unReembolsoParcialRequiereOtraPersonaYNoSeEjecutaDosVeces() {
        Session admin = login(User.UserRole.ADMIN);
        Session manager = login(User.UserRole.GERENTE);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = createLoan(admin, client(), null);
        passDays(loan, 30);
        long payment = pay(operator, loan, "400", UUID.randomUUID()).body().path("paymentId").asLong();
        Map<String, Object> request = Map.of("type", "PAYMENT_REFUND", "paymentId", payment, "amount", 150,
                "reason", "Cobro de más de ejemplo");

        Response effect = call(HttpMethod.POST, url(loan, "/adjustments/preview"), operator.token(), request);
        assertThat(effect.body().path("balanceAfter").decimalValue()).isEqualByComparingTo("950");

        long id = call(HttpMethod.POST, url(loan, "/adjustments"), manager.token(), request).body().path("id").asLong();
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("800"); // sigue igual
        String action = url(loan, "/adjustments/" + id);

        assertThat(call(HttpMethod.POST, action + "/authorize", operator.token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.POST, action + "/authorize", manager.token(), null).status()).isEqualTo(422);
        assertThat(execute(operator, action).status()).isEqualTo(422); // todavía sin autorizar
        assertThat(call(HttpMethod.POST, action + "/authorize", admin.token(), Map.of("cashDeliveredBy", "OFFICE")).status()).isEqualTo(200);

        List<Integer> statuses = Stream.of(operator, manager)
                .map(s -> CompletableFuture.supplyAsync(() -> execute(s, action).status()))
                .toList().stream().map(CompletableFuture::join).sorted().toList();
        assertThat(statuses).containsExactly(200, 422);

        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("950");
        // El pago original se conserva; la devolución es un movimiento aparte
        assertThat(jdbc.queryForObject("SELECT amount FROM payments WHERE id = ?", BigDecimal.class, payment))
                .isEqualByComparingTo("400");
        assertThat(jdbc.queryForObject("SELECT applied_amount FROM payments WHERE id = ?", BigDecimal.class, payment))
                .isEqualByComparingTo("250");
        Response tooMuch = call(HttpMethod.POST, url(loan, "/adjustments"), operator.token(),
                Map.of("type", "PAYMENT_REFUND", "paymentId", payment, "amount", 251, "reason", "x"));
        assertThat(tooMuch.status()).isEqualTo(422);
        assertReconciled(admin, loan);
    }

    @Test
    void caso15b_elReembolsoParcialDeLaPasarelaQuedaSolicitadoHastaQueAlguienLoAutorice() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);
        notify("151", loan, GatewayPayment.Status.APPROVED, "300", null);

        notify("151", loan, GatewayPayment.Status.APPROVED, "300", "100");
        notify("151", loan, GatewayPayment.Status.APPROVED, "300", "100");

        JsonNode requests = call(HttpMethod.GET, url(loan, "/adjustments"), admin.token(), null).body();
        assertThat(requests).hasSize(1);
        assertThat(requests.path(0).path("status").asText()).isEqualTo("REQUESTED");
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("900");

        // Si después la pasarela devuelve todo, la solicitud se cierra y el préstamo vuelve a su saldo
        notify("151", loan, GatewayPayment.Status.REFUNDED, "300", "300");
        assertThat(loan(admin, loan).path("balance").decimalValue()).isEqualByComparingTo("1200");
        assertThat(call(HttpMethod.GET, url(loan, "/adjustments"), admin.token(), null).body()
                .path(0).path("status").asText()).isEqualTo("REJECTED");
        assertReconciled(admin, loan);
    }

    @Test
    void caso16_seDevuelveElSaldoAFavorNoUsadoDeUnPrestamoLiquidado() {
        Session admin = login(User.UserRole.ADMIN);
        Session operator = login(User.UserRole.OPERADOR);
        long loan = createLoan(admin, client(), null);
        notify("161", loan, GatewayPayment.Status.APPROVED, "1300", null);
        Map<String, Object> request = Map.of("type", "ADVANCE_RETURN", "amount", 100, "reason", "Sobrante de ejemplo");

        long id = call(HttpMethod.POST, url(loan, "/adjustments"), operator.token(), request).body().path("id").asLong();
        assertThat(call(HttpMethod.POST, url(loan, "/adjustments"), operator.token(), request).status())
                .isEqualTo(422); // ya está solicitado
        call(HttpMethod.POST, url(loan, "/adjustments/" + id + "/authorize"), admin.token(), null);
        assertThat(call(HttpMethod.POST, url(loan, "/adjustments/" + id + "/execute"), operator.token(),
                Map.of("reference", " ")).status()).isEqualTo(400);
        assertThat(execute(operator, url(loan, "/adjustments/" + id)).status()).isEqualTo(200);

        JsonNode view = loan(admin, loan);
        assertThat(view.path("creditBalance").decimalValue()).isEqualByComparingTo("0");
        assertThat(view.path("status").asText()).isEqualTo("PAID");
        assertReconciled(admin, loan);
    }

    // ==================== Caso 19: permisos ====================

    @Test
    void caso19_cadaRolVeYHaceSoloLoSuyo() {
        Session admin = login(User.UserRole.ADMIN);
        Session collector = login(User.UserRole.COBRADOR);
        Session other = login(User.UserRole.COBRADOR);
        var client = client();
        long loan = createLoan(admin, client, collector.user());
        long payment = pay(collector, loan, "300", UUID.randomUUID()).body().path("paymentId").asLong();

        assertThat(get(collector, url(loan, "/finance"))).isEqualTo(200);
        assertThat(get(collector, url(loan, "/payments/" + payment + "/detail"))).isEqualTo(200);
        assertThat(get(other, url(loan, "/finance"))).isEqualTo(403);
        assertThat(get(other, url(loan, "/payments/" + payment + "/detail"))).isEqualTo(403);
        assertThat(get(collector, url(loan, "/adjustments"))).isEqualTo(403);
        assertThat(get(collector, url(loan, "/reconciliation"))).isEqualTo(403);
        assertThat(call(HttpMethod.PUT, url(loan, "/moratory-terms"), collector.token(), Map.of()).status())
                .isEqualTo(403);
        assertThat(call(HttpMethod.PUT, url(loan, "/moratory-terms"), login(User.UserRole.OPERADOR).token(), Map.of())
                .status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, url(loan, "/finance"), null, null).status()).isIn(401, 403);

        // Portal: el enlace del cliente solo abre sus propios pagos
        String token = portalToken(admin, client.getId());
        assertThat(call(HttpMethod.GET, "/api/v1/loans/by-magic-link/" + token + "/payments/" + payment + "/detail",
                null, null).status()).isEqualTo(200);
        long foreign = createLoan(admin, client(), null);
        long foreignPayment = pay(admin, foreign, "300", UUID.randomUUID()).body().path("paymentId").asLong();
        assertThat(call(HttpMethod.GET, "/api/v1/loans/by-magic-link/" + token + "/payments/" + foreignPayment
                + "/detail", null, null).status()).isEqualTo(404);
    }

    @Test
    void elHistorialNoSePuedeModificarNiBorrar() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);
        pay(admin, loan, "300", UUID.randomUUID());

        assertThatThrownBy(() -> jdbc.update("UPDATE loan_movements SET amount = 1 WHERE loan_id = ?", loan))
                .hasMessageContaining("no se modifica");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM loan_movements WHERE loan_id = ?", loan))
                .hasMessageContaining("no se modifica");
    }

    // ==================== Apoyo ====================

    private String portalToken(Session office, Long clientId) {
        Response issued = call(HttpMethod.POST, "/api/v1/clients/" + clientId + "/portal-link", office.token(), null);
        assertThat(issued.status()).isEqualTo(200);
        String url = issued.body().path("url").asText();
        return url.substring(url.indexOf("token=") + 6);
    }

    private static String url(long loan, String suffix) {
        return "/api/v1/loans/" + loan + suffix;
    }

    private JsonNode loan(Session session, long id) {
        return call(HttpMethod.GET, "/api/v1/loans/" + id, session.token(), null).body();
    }

    private int get(Session session, String url) {
        return call(HttpMethod.GET, url, session.token(), null).status();
    }

    private Response execute(Session session, String action) {
        return call(HttpMethod.POST, action + "/execute", session.token(), Map.of("reference", "Comprobante-ejemplo"));
    }

    private void assertReconciled(Session office, long loan) {
        Response result = call(HttpMethod.GET, url(loan, "/reconciliation"), office.token(), null);
        assertThat(result.body().path("matches").asBoolean()).as(result.body().toString()).isTrue();
    }

    private BigDecimal paidInSchedule(long loan) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(paid_amount), 0) FROM payment_schedules WHERE loan_id = ?",
                BigDecimal.class, loan);
    }

    /** Préstamo cuya primera cuota todavía no vence. */
    private long futureLoan(Session office) {
        Map<String, Object> request = loanRequest(client(), null);
        request.put("startDate", LocalDate.now().plusDays(10).toString());
        Response created = call(HttpMethod.POST, "/api/v1/loans", office.token(), request);
        assertThat(created.status()).as(created.body().toString()).isEqualTo(201);
        return created.body().path("id").asLong();
    }

    /** Recorre las fechas del préstamo hacia atrás: equivale a que hayan pasado esos días. */
    private void passDays(long loan, int days) {
        jdbc.update("UPDATE payment_schedules SET due_date = due_date - ? WHERE loan_id = ?", days, loan);
        jdbc.update("UPDATE loans SET next_payment_date = next_payment_date - ?, start_date = start_date - ? "
                + "WHERE id = ?", days, days, loan);
    }

    /** Como los préstamos que hoy existen en producción: con importe pagado y sin cuotas. */
    private long loanWithoutSchedule(Session office, String total, String paid) {
        long loan = createLoan(office, client(), null);
        jdbc.update("DELETE FROM payment_schedules WHERE loan_id = ?", loan);
        jdbc.update("UPDATE loans SET total_amount = ?, paid_amount = ?, balance = ? WHERE id = ?",
                new BigDecimal(total), new BigDecimal(paid), new BigDecimal(total).subtract(new BigDecimal(paid)), loan);
        // La apertura que la migración habría escrito para este préstamo
        jdbc.update("INSERT INTO loan_movements (loan_id, kind, concept, amount, effective_date) "
                + "VALUES (?, 'OPENING', 'BALANCE', ?, CURRENT_DATE)", loan, new BigDecimal(paid));
        return loan;
    }

    private void notify(String id, long loan, GatewayPayment.Status status, String amount, String refunded) {
        when(gateway.findPayment(id)).thenReturn(java.util.Optional.of(new GatewayPayment(id, loan, status, "ejemplo",
                new BigDecimal(amount), refunded == null ? null : new BigDecimal(refunded))));
        String signature;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(), "HmacSHA256"));
            signature = "ts=1700000000,v1=" + HexFormat.of().formatHex(
                    mac.doFinal(("id:" + id + ";request-id:req-1;ts:1700000000;").getBytes()));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
        assertThat(call(HttpMethod.POST, "/api/v1/payments/mercadopago/webhook?data.id=" + id + "&type=payment", null,
                Map.of("type", "payment", "data", Map.of("id", id)), "x-signature", signature,
                "x-request-id", "req-1").status()).isEqualTo(200);
    }
}
