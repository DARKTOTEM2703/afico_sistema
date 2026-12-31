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
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Condiciones de mora: fecha efectiva, y autorización de otra persona cuando reducen lo que se debe. */
class MoraAutorizadaTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void reducirOQuitarMoraExigeMotivoOtraPersonaYQuedaAuditado() {
        Session admin = login(User.UserRole.ADMIN);
        Session manager = login(User.UserRole.GERENTE);
        Session collector = login(User.UserRole.COBRADOR);
        long loan = overdueLoan(admin);
        jdbc.update("UPDATE loans SET collector_id = ? WHERE id = ?", collector.user().getId(), loan);
        assertThat(save(admin, loan, terms(36)).status()).isEqualTo(200); // agregar mora no requiere a nadie más
        BigDecimal before = moratory(admin, loan);
        assertThat(before).isPositive();

        Map<String, Object> lower = terms(12);
        assertThat(save(admin, loan, lower).status()).isEqualTo(422); // sin motivo
        lower.put("reason", "Acuerdo con el cliente");
        Response pending = save(admin, loan, lower);
        assertThat(pending.status()).isEqualTo(202);
        long change = pending.body().path("pendingTerms").path("id").asLong();
        assertThat(pending.body().path("terms").path("rate").decimalValue()).isEqualByComparingTo("36");
        assertThat(moratory(admin, loan)).isEqualByComparingTo(before);
        assertThat(finance(collector, loan).path("moratoryDue").decimalValue()).isEqualByComparingTo(before);
        assertThat(finance(collector, loan).hasNonNull("pendingTerms")).isFalse();
        assertThat(save(manager, loan, terms(48)).status()).isEqualTo(422); // una solicitud a la vez

        String action = url(loan, "/moratory-terms/changes/" + change);
        assertThat(call(HttpMethod.POST, action + "/authorize", admin.token(), null).status()).isEqualTo(422);
        assertThat(call(HttpMethod.POST, action + "/authorize", login(User.UserRole.OPERADOR).token(), null).status())
                .isEqualTo(403);
        Response authorized = call(HttpMethod.POST, action + "/authorize", manager.token(), null);
        assertThat(authorized.status()).as(authorized.body().toString()).isEqualTo(200);
        assertThat(authorized.body().path("terms").path("rate").decimalValue()).isEqualByComparingTo("12");

        Map<String, Object> remove = terms(0);
        remove.put("reason", "Quitar la mora");
        long rejected = save(manager, loan, remove).body().path("pendingTerms").path("id").asLong();
        assertThat(rejected).isPositive();
        call(HttpMethod.POST, url(loan, "/moratory-terms/changes/" + rejected + "/reject"), admin.token(),
                Map.of("note", "No procede"));
        assertThat(finance(admin, loan).path("terms").path("rate").decimalValue()).isEqualByComparingTo("12");

        JsonNode audit = call(HttpMethod.GET, url(loan, "/moratory-terms/changes"), login(User.UserRole.OPERADOR)
                .token(), null).body();
        assertThat(audit).hasSize(3);
        assertThat(audit.path(0).path("status").asText()).isEqualTo("REJECTED");
        assertThat(audit.path(1).path("status").asText()).isEqualTo("APPLIED");
        assertThat(audit.path(1).path("reason").asText()).isEqualTo("Acuerdo con el cliente");
        assertThat(audit.path(1).path("requestedBy").asText()).isNotBlank();
        assertThat(audit.path(1).path("decidedBy").asText()).isNotBlank();
        assertThatThrownBy(() -> jdbc.update("DELETE FROM moratory_terms_changes WHERE loan_id = ?", loan))
                .hasMessageContaining("no se modifica ni se borra");
    }

    @Test
    void unCambioRigeDesdeSuFechaYCorregirHaciaAtrasSoloConAutorizacion() {
        Session admin = login(User.UserRole.ADMIN);
        Session manager = login(User.UserRole.GERENTE);
        long loan = overdueLoan(admin);
        LocalDate past = LocalDate.now().minusDays(60);

        save(admin, loan, terms(36));
        BigDecimal fromToday = moratory(admin, loan); // los días anteriores no tenían condiciones
        JsonNode lines = finance(admin, loan).path("moratoryLines");
        assertThat(lines).allSatisfy(line -> assertThat(line.path("days").asInt()).isEqualTo(1));

        Map<String, Object> earlier = terms(36);
        earlier.put("effectiveFrom", past.toString());
        assertThat(save(admin, loan, earlier).status()).isEqualTo(422); // nunca anterior a hoy
        earlier.put("retroactive", true);
        assertThat(save(admin, loan, earlier).status()).isEqualTo(422); // falta el motivo
        earlier.put("reason", "El contrato ya la fijaba");
        Response pending = save(admin, loan, earlier);
        assertThat(pending.status()).isEqualTo(202);
        assertThat(moratory(admin, loan)).isEqualByComparingTo(fromToday);

        long change = pending.body().path("pendingTerms").path("id").asLong();
        call(HttpMethod.POST, url(loan, "/moratory-terms/changes/" + change + "/authorize"), manager.token(), null);
        assertThat(moratory(admin, loan)).isGreaterThan(fromToday);
        JsonNode applied = call(HttpMethod.GET, url(loan, "/moratory-terms/changes"), admin.token(), null).body()
                .path(0);
        assertThat(applied.path("retroactive").asBoolean()).isTrue();
        assertThat(applied.path("effectiveFrom").asText()).isEqualTo(past.toString());
    }

    /** Préstamo de cargo fijo con todas sus cuotas vencidas hace semanas. */
    private long overdueLoan(Session office) {
        long loan = createLoan(office, client(), null);
        jdbc.update("UPDATE payment_schedules SET due_date = due_date - 30 WHERE loan_id = ?", loan);
        jdbc.update("UPDATE loans SET next_payment_date = next_payment_date - 30 WHERE id = ?", loan);
        return loan;
    }

    private static Map<String, Object> terms(int rate) {
        return new HashMap<>(Map.of("rate", rate, "ratePeriod", "ANNUAL", "dayBasis", 360, "rounding", "HALF_UP",
                "accrualStart", LocalDate.now().minusYears(1).toString(), "contractReference", "Contrato de ejemplo"));
    }

    private Response save(Session session, long loan, Map<String, Object> terms) {
        return call(HttpMethod.PUT, url(loan, "/moratory-terms"), session.token(), terms);
    }

    private JsonNode finance(Session session, long loan) {
        return call(HttpMethod.GET, url(loan, "/finance"), session.token(), null).body();
    }

    private BigDecimal moratory(Session session, long loan) {
        return finance(session, loan).path("moratoryDue").decimalValue();
    }

    private static String url(long loan, String suffix) {
        return "/api/v1/loans/" + loan + suffix;
    }
}
