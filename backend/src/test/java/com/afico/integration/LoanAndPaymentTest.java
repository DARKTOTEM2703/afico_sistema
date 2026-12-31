package com.afico.integration;

import com.afico.application.dto.LoanConditions;
import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.domain.model.User.UserRole;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class LoanAndPaymentTest extends IntegrationTest {

    @Autowired CreateLoanUseCase createLoanUseCase;

    Session office;
    Session collector;

    @BeforeEach
    void sessions() {
        office = login(UserRole.OPERADOR);
        collector = login(UserRole.COBRADOR);
    }

    @Test
    void elPrestamoNuevoIncluyeElInteresYSuCronogramaCuadra() {
        var response = call(HttpMethod.POST, "/api/v1/loans", office.token(), loanRequest(client(), collector.user()));

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.body().path("totalAmount").decimalValue()).isEqualByComparingTo("1200");
        assertThat(response.body().path("balance").decimalValue()).isEqualByComparingTo("1200");
        assertThat(response.body().path("collectorId").asText()).isEqualTo(collector.user().getId().toString());

        var schedule = call(HttpMethod.GET, "/api/v1/loans/" + response.body().path("id").asText() + "/schedule",
                office.token(), null).body();
        assertThat(schedule).hasSize(7);
        BigDecimal sum = BigDecimal.ZERO;
        for (var installment : schedule) {
            sum = sum.add(installment.path("expectedAmount").decimalValue());
            assertThat(LocalDate.parse(installment.path("dueDate").asText()).getDayOfWeek()).isNotEqualTo(DayOfWeek.SUNDAY);
        }
        assertThat(sum).isEqualByComparingTo("1200");
    }

    @Test
    void unCobradorNoPuedeOtorgarNiRefinanciar() {
        assertThat(call(HttpMethod.POST, "/api/v1/loans", collector.token(), loanRequest(client(), null)).status())
                .isEqualTo(403);
        long loan = createLoan(office, client(), collector.user());
        assertThat(call(HttpMethod.POST, "/api/v1/loans/" + loan + "/refinance", collector.token(), null).status())
                .isEqualTo(403);
    }

    @Test
    void reenviarElMismoCobroNoLoAplicaDosVeces() {
        long loan = createLoan(office, client(), collector.user());
        UUID transaction = UUID.randomUUID();

        assertThat(pay(collector, loan, "200", transaction).status()).isEqualTo(201);
        var resent = pay(collector, loan, "200", transaction);

        assertThat(resent.status()).isEqualTo(200);
        assertThat(resent.body().path("duplicate").asBoolean()).isTrue();
        assertThat(balance(office, loan)).isEqualByComparingTo("1000");
        assertThat(pay(collector, loan, "300", transaction).status()).isEqualTo(409);
    }

    @Test
    void cobrarConservaAlCobradorAsignadoYLiquidarCierraElPrestamo() {
        long loan = createLoan(office, client(), collector.user());
        pay(collector, loan, "200", UUID.randomUUID());

        var afterPayment = call(HttpMethod.GET, "/api/v1/loans/" + loan, office.token(), null).body();
        assertThat(afterPayment.path("collectorId").asText()).isEqualTo(collector.user().getId().toString());

        assertThat(pay(collector, loan, "1000.01", UUID.randomUUID()).status()).isEqualTo(422);
        var last = pay(collector, loan, "1000", UUID.randomUUID());
        assertThat(last.body().path("loanStatus").asText()).isEqualTo("PAID");
        assertThat(last.body().path("newBalance").decimalValue()).isEqualByComparingTo("0");
        assertThat(pay(collector, loan, "1", UUID.randomUUID()).status()).isEqualTo(422);
    }

    @Test
    void dosCobrosSimultaneosPorElTotalSoloAplicanUno() throws Exception {
        long loan = createLoan(office, client(), collector.user());
        List<Integer> statuses = inParallel(6, () -> pay(collector, loan, "1200", UUID.randomUUID()).status());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 422).hasSize(5);
        assertThat(balance(office, loan)).isEqualByComparingTo("0");
    }

    @Test
    void elMismoCobroEnviadoAlaVezSeRegistraUnaSolaVez() throws Exception {
        long loan = createLoan(office, client(), collector.user());
        UUID transaction = UUID.randomUUID();
        List<Integer> statuses = inParallel(6, () -> pay(collector, loan, "200", transaction).status());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(5);
        assertThat(balance(office, loan)).isEqualByComparingTo("1000");
    }

    @Test
    void laVisitaSeValidaContraLosDatosDelClienteEnLaBase() {
        var client = client();
        long loan = createLoan(office, client, collector.user());

        var near = call(HttpMethod.POST, "/api/v1/payments", collector.token(), Map.of("loanId", loan, "amount", 10,
                "collectorLatitude", 20.9675, "collectorLongitude", -89.6237, "qrCode", client.getQrToken().toString()));
        assertThat(near.body().path("gpsValidated").asBoolean()).isTrue();
        assertThat(near.body().path("qrValidated").asBoolean()).isTrue();

        // Un cobrador que envía su propia posición como si fuera la del cliente no logra validar la visita
        var far = call(HttpMethod.POST, "/api/v1/payments", collector.token(), Map.of("loanId", loan, "amount", 10,
                "collectorLatitude", 21.5, "collectorLongitude", -89.0, "clientLatitude", 21.5, "clientLongitude", -89.0,
                "qrCode", "inventado"));
        assertThat(far.status()).isEqualTo(201);
        assertThat(far.body().path("gpsValidated").asBoolean()).isFalse();
        assertThat(far.body().path("qrValidated").asBoolean()).isFalse();
        assertThat(far.body().path("warning").asText()).contains("domicilio");
    }

    @Test
    void laMoraYLaRutaSalenDelCronograma() {
        var client = client();
        var conditions = LoanConditions.of(new BigDecimal("1000"), new BigDecimal("20"), "DAILY", "FLAT", 26, null);
        var loan = createLoanUseCase.createLoan(client.getId(), conditions, LocalDate.now().minusDays(20),
                collector.user().getId());

        var view = call(HttpMethod.GET, "/api/v1/loans/" + loan.getId(), collector.token(), null).body();
        assertThat(view.path("paymentStatus").asText()).isEqualTo("MUY_ATRASADO");
        assertThat(view.path("daysOverdue").asInt()).isBetween(19, 20);

        var route = call(HttpMethod.GET, "/api/v1/loans/route", collector.token(), null).body();
        assertThat(route).hasSize(1);
        assertThat(route.get(0).path("amountDue").decimalValue()).isGreaterThan(new BigDecimal("700"));

        var dashboard = call(HttpMethod.GET, "/api/v1/loans/dashboard", office.token(), null).body();
        assertThat(dashboard.path("muyAtrasados").asInt()).isPositive();
        assertThat(dashboard.path("cobranzaDiaria")).hasSize(14);
        assertThat(call(HttpMethod.GET, "/api/v1/loans/dashboard", collector.token(), null).status()).isEqualTo(403);
    }

    @Test
    void refinanciarCierraElAnteriorYConservaLaCartera() {
        var manager = login(UserRole.GERENTE);
        long loan = createLoan(office, client(), collector.user());
        pay(collector, loan, "200", UUID.randomUUID());

        var response = call(HttpMethod.POST, "/api/v1/loans/" + loan + "/refinance", manager.token(), null);

        assertThat(response.status()).as(response.body().toString()).isEqualTo(201);
        assertThat(response.body().path("previousLoanId").asLong()).isEqualTo(loan);
        assertThat(response.body().path("amount").decimalValue()).isEqualByComparingTo("1000");
        assertThat(response.body().path("collectorId").asText()).isEqualTo(collector.user().getId().toString());
        assertThat(pay(collector, loan, "10", UUID.randomUUID()).status()).isEqualTo(422);
    }

    private static List<Integer> inParallel(int times, Callable<Integer> task) throws Exception {
        try (var pool = new AutoCloseablePool(times)) {
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> future : pool.executor.invokeAll(java.util.Collections.nCopies(times, task))) {
                results.add(future.get());
            }
            return results;
        }
    }

    private static final class AutoCloseablePool implements AutoCloseable {
        final java.util.concurrent.ExecutorService executor;

        AutoCloseablePool(int size) {
            executor = Executors.newFixedThreadPool(size);
        }

        @Override
        public void close() {
            executor.shutdownNow();
        }
    }
}
