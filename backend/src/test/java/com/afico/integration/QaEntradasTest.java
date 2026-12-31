package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

/** Entradas fuera de rango halladas probando las pantallas. */
class QaEntradasTest extends IntegrationTest {

    @Test
    void laTasaMoratoriaFueraDeRangoEsUnErrorDeValidacion() {
        Session admin = login(User.UserRole.ADMIN);
        long loan = createLoan(admin, client(), null);

        Response response = call(HttpMethod.PUT, "/api/v1/loans/" + loan + "/moratory-terms", admin.token(),
                Map.of("rate", 1000, "retroactive", false));

        assertThat(response.status()).as(response.body().toString()).isEqualTo(400);
        assertThat(response.body().path("fields").has("rate")).isTrue();
    }

    @Test
    void elComparadorTieneTopesEnMoraYCosto() {
        Session operator = login(User.UserRole.OPERADOR);
        var request = Map.of(
                "offers", List.of(Map.of("principal", 10000, "interestRate", 24, "frequency", "MONTHLY",
                        "termMonths", 12)),
                "scenarios", List.of(Map.of("name", "Normal", "uncollectedPercent", 0, "operatingCost", 1e20,
                        "delayDays", 1)),
                "moratory", Map.of("rate", 1e30, "ratePeriod", "ANNUAL", "dayBasis", 360, "rounding", "HALF_UP"));

        Response response = call(HttpMethod.POST, "/api/v1/simulation/loans", operator.token(), request);

        assertThat(response.status()).as(response.body().toString()).isEqualTo(400);
        assertThat(response.body().path("fields").has("scenarios[0].operatingCost")).isTrue();
        assertThat(response.body().path("fields").has("moratory.rate")).isTrue();
    }

    @Test
    void noSeOtorgaUnPrestamoCuyasCuotasNoAbonanACapital() {
        Session operator = login(User.UserRole.OPERADOR);
        var request = loanRequest(client(), null);
        request.putAll(Map.of("principalAmount", 100, "interestRate", 24, "frequency", "MONTHLY",
                "interestMethod", "AMORTIZED", "numberOfInstallments", 360,
                "startDate", LocalDate.now().plusMonths(1).toString()));

        Response response = call(HttpMethod.POST, "/api/v1/loans", operator.token(), request);

        assertThat(response.status()).as(response.body().toString()).isEqualTo(422);
    }

    @Test
    void laFechaDelPrimerPagoTieneTope() {
        Session operator = login(User.UserRole.OPERADOR);
        var request = loanRequest(client(), null);
        request.put("startDate", "9999-12-31");

        assertThat(call(HttpMethod.POST, "/api/v1/loans", operator.token(), request).status()).isEqualTo(422);
    }

    @Test
    void elMismoTelefonoConLadaDePaisNoCreaOtroCliente() {
        Session operator = login(User.UserRole.OPERADOR);
        String phone = "771" + ThreadLocalRandom.current().nextLong(1_000_000, 9_999_999);

        assertThat(newClient(operator, phone).status()).isEqualTo(201);
        assertThat(newClient(operator, "+52" + phone).status()).isEqualTo(409);
        assertThat(newClient(operator, "52" + phone).status()).isEqualTo(409);
    }

    @Test
    void lasEntradasInvalidasNoSonErroresDelServidor() {
        Session admin = login(User.UserRole.ADMIN);

        assertThat(call(HttpMethod.POST, "/api/v1/files/profile-image", admin.token(), Map.of()).status())
                .isEqualTo(400);
        assertThat(call(HttpMethod.GET, "/api/v1/payments?to=%2B999999999-12-31", admin.token(), null).status())
                .isEqualTo(400);
    }

    private Response newClient(Session office, String phone) {
        return call(HttpMethod.POST, "/api/v1/clients", office.token(),
                Map.of("fullName", "Persona de Prueba", "phone", phone, "address", "Calle 60"));
    }
}
