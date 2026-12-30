package com.afico.integration;

import com.afico.application.dto.GatewayPayment;
import com.afico.application.dto.GatewayPayment.Status;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.PaymentGatewayException;
import com.afico.domain.model.User.UserRole;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Cobro con tarjeta y notificaciones de Mercado Pago. */
class OnlinePaymentTest extends IntegrationTest {

    Session office;
    long loan;
    String paymentId;

    @BeforeEach
    void loan() {
        office = login(UserRole.OPERADOR);
        loan = createLoan(office, client(), null);
        paymentId = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000, 999_999_999));
    }

    @Test
    void unaNotificacionFirmadaAplicaElPagoUnaSolaVez() throws Exception {
        gatewayReports(Status.APPROVED, "300");

        assertThat(notify(paymentId, sign(paymentId)).status()).isEqualTo(200);
        assertThat(notify(paymentId, sign(paymentId)).status()).isEqualTo(200);

        assertThat(balance(office, loan)).isEqualByComparingTo("900");
        var listed = call(HttpMethod.GET, "/api/v1/payments/loan/" + loan, office.token(), null).body();
        assertThat(listed).hasSize(1);
        assertThat(listed.get(0).path("paymentMethod").asText()).isEqualTo("TARJETA");
    }

    @Test
    void sinFirmaValidaNoSeConsultaNiSeAplicaNada() throws Exception {
        gatewayReports(Status.APPROVED, "300");

        assertThat(notify(paymentId, "ts=1700000000,v1=" + "0".repeat(64)).status()).isEqualTo(401);
        // Firma auténtica, pero de otro pago
        assertThat(notify(paymentId, sign("999")).status()).isEqualTo(401);
        assertThat(call(HttpMethod.POST, url(paymentId), null, Map.of()).status()).isEqualTo(401);

        verify(gateway, never()).findPayment(any());
        assertThat(balance(office, loan)).isEqualByComparingTo("1200");
    }

    @Test
    void unReembolsoDevuelveElSaldoYUnAvisoAtrasadoNoLoRevive() throws Exception {
        gatewayReports(Status.APPROVED, "300");
        notify(paymentId, sign(paymentId));
        gatewayReports(Status.REFUNDED, "300");
        notify(paymentId, sign(paymentId));
        assertThat(balance(office, loan)).isEqualByComparingTo("1200");

        gatewayReports(Status.APPROVED, "300");
        notify(paymentId, sign(paymentId));
        assertThat(balance(office, loan)).isEqualByComparingTo("1200");
    }

    @Test
    void unPagoPendienteSeAplicaCuandoSeAprueba() throws Exception {
        gatewayReports(Status.PENDING, "300");
        notify(paymentId, sign(paymentId));
        assertThat(balance(office, loan)).isEqualByComparingTo("1200");

        gatewayReports(Status.APPROVED, "300");
        notify(paymentId, sign(paymentId));
        assertThat(balance(office, loan)).isEqualByComparingTo("900");
    }

    @Test
    void siLaPasarelaFallaSeRespondeErrorParaQueReintente() throws Exception {
        when(gateway.findPayment(paymentId)).thenThrow(new PaymentGatewayException("sin respuesta", false, null));
        assertThat(notify(paymentId, sign(paymentId)).status()).isEqualTo(502);
    }

    @Test
    void variosClicsAlaVezCobranLaTarjetaUnaSolaVez() throws Exception {
        String key = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(key))).thenAnswer(call -> {
            Thread.sleep(300);
            return payment(Status.APPROVED, "300");
        });
        List<Integer> statuses = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(5);
        try {
            Callable<Integer> click = () -> charge(key, 300).status();
            for (Future<Integer> result : pool.invokeAll(Collections.nCopies(5, click))) {
                statuses.add(result.get());
            }
        } finally {
            pool.shutdownNow();
        }

        verify(gateway, times(1)).charge(any(), eq(key));
        assertThat(statuses).contains(200).allMatch(s -> s == 200 || s == 409);
        assertThat(balance(office, loan)).isEqualByComparingTo("900");

        var repeated = charge(key, 300);
        assertThat(repeated.body().path("paymentId").asText()).isEqualTo(paymentId);
        verify(gateway, times(1)).charge(any(), eq(key));
        assertThat(charge(key, 400).status()).isEqualTo(409);
    }

    @Test
    void noSeCobraMasQueElSaldoNiSeFiltranErroresDeLaPasarela() {
        String key = UUID.randomUUID().toString();
        assertThat(charge(key, 5000).status()).isEqualTo(422);
        verify(gateway, never()).charge(any(), any());

        when(gateway.charge(any(), eq(key))).thenThrow(new PaymentGatewayException("detalle interno", true, null));
        var rejected = charge(key, 100);
        assertThat(rejected.status()).isEqualTo(502);
        assertThat(rejected.body().toString()).doesNotContain("detalle interno");
        assertThat(balance(office, loan)).isEqualByComparingTo("1200");
    }

    @Test
    void repetirElCobroQueLiquidoElPrestamoDevuelveLaRespuestaOriginal() {
        String key = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(key))).thenReturn(payment(Status.APPROVED, "1200"));
        assertThat(charge(key, 1200).status()).isEqualTo(200);

        var repeated = charge(key, 1200);
        assertThat(repeated.status()).as(repeated.body().toString()).isEqualTo(200);
        assertThat(repeated.body().path("paymentId").asText()).isEqualTo(paymentId);
        verify(gateway, times(1)).charge(any(), eq(key));
    }

    @Test
    void sinSaberElResultadoNoSeCobraDeNuevoConLaMismaClave() {
        String key = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(key))).thenThrow(new PaymentGatewayException("sin respuesta", false, null));
        assertThat(charge(key, 300).status()).isEqualTo(502);
        assertThat(charge(key, 300).status()).isEqualTo(409);
        verify(gateway, times(1)).charge(any(), eq(key));
    }

    @Test
    void elAvisoDeAprobadoYLaRespuestaDelCobroAbonanUnaSolaVez() throws Exception {
        String key = UUID.randomUUID().toString();
        gatewayReports(Status.APPROVED, "300");
        when(gateway.charge(any(), eq(key))).thenAnswer(call -> {
            notify(paymentId, sign(paymentId)); // el webhook llega antes que la respuesta del cobro
            return payment(Status.APPROVED, "300");
        });
        assertThat(charge(key, 300).status()).isEqualTo(200);
        assertThat(balance(office, loan)).isEqualByComparingTo("900");
    }

    @Test
    void avisosAprobadosSimultaneosAbonanUnaSolaVez() throws Exception {
        gatewayReports(Status.APPROVED, "300");
        String signature = sign(paymentId);
        assertThat(atOnce(8, () -> notify(paymentId, signature).status())).containsOnly(200);
        assertThat(balance(office, loan)).isEqualByComparingTo("900");
    }

    @Test
    void avisosDePagosDistintosALaVezNoPierdenNingunAbono() throws Exception {
        List<Callable<Integer>> notices = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String id = paymentId + i;
            when(gateway.findPayment(id)).thenReturn(Optional.of(
                    new GatewayPayment(id, loan, Status.APPROVED, "accredited", new BigDecimal("100"), BigDecimal.ZERO)));
            String signature = sign(id);
            notices.add(() -> notify(id, signature).status());
        }
        assertThat(allAtOnce(notices)).containsOnly(200);
        assertThat(balance(office, loan)).isEqualByComparingTo("600");
    }

    @Test
    void dosClavesDistintasALaVezNoCobranDosVecesElMismoPrestamo() throws Exception {
        chargesApprove("300");

        List<Integer> statuses = atOnce(5, () -> charge(UUID.randomUUID().toString(), 300).status());

        verify(gateway, times(1)).charge(any(), any());
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409, 409, 409);
        assertThat(balance(office, loan)).isEqualByComparingTo("900");
    }

    @Test
    void mientrasUnCobroSigaSinConfirmarNoSeAbreOtroDelMismoPrestamo() throws Exception {
        String first = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(first))).thenReturn(payment(Status.PENDING, "300"));
        assertThat(charge(first, 300).status()).isEqualTo(200);

        assertThat(charge(UUID.randomUUID().toString(), 300).status()).isEqualTo(409);
        verify(gateway, times(1)).charge(any(), any());

        gatewayReports(Status.APPROVED, "300");
        notify(paymentId, sign(paymentId));
        String next = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(next))).thenReturn(new GatewayPayment(paymentId + "7", loan,
                Status.APPROVED, "accredited", new BigDecimal("300"), BigDecimal.ZERO));
        assertThat(charge(next, 300).status()).isEqualTo(200);
        assertThat(balance(office, loan)).isEqualByComparingTo("600");
    }

    @Test
    void siNoSeSabeSiSeCobroTampocoSeAbreOtroCobroConOtraClave() {
        String first = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(first))).thenThrow(new PaymentGatewayException("sin respuesta", false, null));
        assertThat(charge(first, 300).status()).isEqualTo(502);

        assertThat(charge(UUID.randomUUID().toString(), 300).status()).isEqualTo(409);
        verify(gateway, times(1)).charge(any(), any());
    }

    @Test
    void elAvisoResuelveUnCobroCuyaRespuestaNuncaLlego() throws Exception {
        String key = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(key))).thenThrow(new PaymentGatewayException("sin respuesta", false, null));
        assertThat(charge(key, 300).status()).isEqualTo(502);

        when(gateway.findPayment(paymentId)).thenReturn(Optional.of(new GatewayPayment(paymentId, loan,
                Status.APPROVED, "accredited", new BigDecimal("300"), BigDecimal.ZERO, key)));
        notify(paymentId, sign(paymentId));

        var repeated = charge(key, 300);
        assertThat(repeated.body().path("status").asText()).isEqualTo("APPROVED");
        assertThat(repeated.body().path("paymentId").asText()).isEqualTo(paymentId);
        String next = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(next))).thenReturn(new GatewayPayment(paymentId + "7", loan,
                Status.APPROVED, "accredited", new BigDecimal("300"), BigDecimal.ZERO));
        assertThat(charge(next, 300).status()).isEqualTo(200);
        verify(gateway, times(1)).charge(any(), eq(key));
    }

    @Test
    void unCobroQueNuncaSalioHaciaLaPasarelaNoBloqueaElPrestamo() {
        String first = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(first))).thenThrow(new BusinessRuleException("Pagos en línea sin configurar"));
        assertThat(charge(first, 300).status()).isEqualTo(422);

        String next = UUID.randomUUID().toString();
        when(gateway.charge(any(), eq(next))).thenReturn(payment(Status.APPROVED, "300"));
        assertThat(charge(next, 300).status()).isEqualTo(200);
    }

    @Test
    void repetirLaClaveDeUnCobroPendienteRespondeLoQueYaConfirmoElWebhook() throws Exception {
        for (Status confirmed : List.of(Status.APPROVED, Status.REJECTED)) {
            String key = UUID.randomUUID().toString();
            paymentId = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000, 999_999_999));
            when(gateway.charge(any(), eq(key))).thenReturn(payment(Status.PENDING, "300"));
            assertThat(charge(key, 300).body().path("status").asText()).isEqualTo("PENDING");
            assertThat(charge(key, 300).body().path("status").asText()).isEqualTo("PENDING");

            gatewayReports(confirmed, "300");
            notify(paymentId, sign(paymentId));

            var repeated = charge(key, 300);
            assertThat(repeated.body().path("status").asText()).isEqualTo(confirmed.name());
            assertThat(repeated.body().path("success").asBoolean()).isEqualTo(confirmed == Status.APPROVED);
            assertThat(repeated.body().path("paymentId").asText()).isEqualTo(paymentId);
            verify(gateway, times(1)).charge(any(), eq(key));
        }
    }

    @Test
    void unReembolsoQueLlegaAntesQueLaAprobacionNoAbona() throws Exception {
        gatewayReports(Status.REFUNDED, "300");
        assertThat(notify(paymentId, sign(paymentId)).status()).isEqualTo(200);
        gatewayReports(Status.APPROVED, "300");
        assertThat(notify(paymentId, sign(paymentId)).status()).isEqualTo(200);
        assertThat(balance(office, loan)).isEqualByComparingTo("1200");
    }

    @Test
    void unAvisoAtrasadoDePendienteORechazadoNoDeshaceElAbono() throws Exception {
        gatewayReports(Status.APPROVED, "300");
        notify(paymentId, sign(paymentId));
        for (Status late : List.of(Status.PENDING, Status.REJECTED)) {
            gatewayReports(late, "300");
            assertThat(notify(paymentId, sign(paymentId)).status()).isEqualTo(200);
            assertThat(balance(office, loan)).isEqualByComparingTo("900");
        }
    }

    private void chargesApprove(String amount) {
        when(gateway.charge(any(), any())).thenAnswer(call -> {
            Thread.sleep(300);
            return new GatewayPayment(String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000, 9_000_000_000L)),
                    loan, Status.APPROVED, "accredited", new BigDecimal(amount), BigDecimal.ZERO);
        });
    }

    private static <T> List<T> atOnce(int times, Callable<T> task) throws Exception {
        return allAtOnce(Collections.nCopies(times, task));
    }

    private static <T> List<T> allAtOnce(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            List<T> results = new ArrayList<>();
            for (Future<T> result : pool.invokeAll(tasks)) {
                results.add(result.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private Response charge(String key, int amount) {
        return call(HttpMethod.POST, "/api/v1/payments/mercadopago/process-payment", office.token(), Map.of(
                "loanId", loan, "amount", amount, "description", "Pago", "cardToken", "tok_prueba",
                "paymentMethodId", "visa", "cardholderName", "Ana Pérez", "cardholderEmail", "ana@prueba.local",
                "idempotencyKey", key));
    }

    private GatewayPayment payment(Status status, String amount) {
        return new GatewayPayment(paymentId, loan, status, "accredited", new BigDecimal(amount), BigDecimal.ZERO);
    }

    private void gatewayReports(Status status, String amount) {
        when(gateway.findPayment(paymentId)).thenReturn(Optional.of(payment(status, amount)));
    }

    private Response notify(String id, String signature) {
        return call(HttpMethod.POST, url(id), null, Map.of("type", "payment", "data", Map.of("id", id)),
                "x-signature", signature, "x-request-id", "req-1");
    }

    private static String url(String id) {
        return "/api/v1/payments/mercadopago/webhook?data.id=" + id + "&type=payment";
    }

    private static String sign(String id) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(), "HmacSHA256"));
        String text = "id:" + id + ";request-id:req-1;ts:1700000000;";
        return "ts=1700000000,v1=" + HexFormat.of().formatHex(mac.doFinal(text.getBytes()));
    }
}
