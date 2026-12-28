package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SessionTest extends IntegrationTest {

    @Test
    void elTokenDeRenovacionSirveUnaSolaVez() {
        var session = login(UserRole.OPERADOR);
        var renewed = refresh(session.refreshToken());
        assertThat(renewed.status()).isEqualTo(200);
        assertThat(refresh(session.refreshToken()).status()).isEqualTo(401);
        assertThat(refresh(renewed.body().path("refreshToken").asText()).status()).isEqualTo(200);
    }

    @Test
    void unTokenInvalidoSeDistingueDeLaFaltaDePermiso() {
        var collector = login(UserRole.COBRADOR);
        assertThat(call(HttpMethod.GET, "/api/v1/loans", "token.no.valido", null).status()).isEqualTo(401);
        assertThat(call(HttpMethod.GET, "/api/v1/loans", null, null).status()).isEqualTo(401);
        assertThat(call(HttpMethod.GET, "/api/v1/users", collector.token(), null).status()).isEqualTo(403);
    }

    @Test
    void cerrarSesionFuncionaAunqueElTokenDeAccesoHayaVencido() {
        var session = login(UserRole.COBRADOR);
        assertThat(call(HttpMethod.POST, "/api/v1/auth/logout", null,
                Map.of("refreshToken", session.refreshToken())).status()).isEqualTo(200);
        assertThat(refresh(session.refreshToken()).status()).isEqualTo(401);
    }

    @Test
    void soloSeRestableceElAccesoDeCobradores() {
        var operator = login(UserRole.OPERADOR);
        var admin = login(UserRole.ADMIN);
        assertThat(call(HttpMethod.POST, "/api/v1/collectors/" + admin.user().getId() + "/reset-password",
                operator.token(), null).status()).isEqualTo(404);
        assertThat(users.findByEmail(admin.user().getEmail()).orElseThrow().getMagicLinkToken()).isNull();
    }

    @Test
    void cambiarLaContrasenaCierraLasDemasSesiones() {
        var session = login(UserRole.OPERADOR);
        var changed = call(HttpMethod.POST, "/api/v1/auth/change-password-authenticated", session.token(),
                Map.of("currentPassword", PASSWORD, "newPassword", UUID.randomUUID().toString()));
        assertThat(changed.status()).isEqualTo(200);
        assertThat(refresh(session.refreshToken()).status()).isEqualTo(401);
    }

    @Test
    void nadiePuedeCerrarLaSesionDeOtraPersona() {
        var victim = login(UserRole.ADMIN);
        var attacker = login(UserRole.COBRADOR);
        call(HttpMethod.POST, "/api/v1/auth/logout-all?email=" + victim.user().getEmail(), attacker.token(), null);
        assertThat(refresh(victim.refreshToken()).status()).isEqualTo(200);
        assertThat(refresh(attacker.refreshToken()).status()).isEqualTo(401);
    }

    @Test
    void suspenderAUnUsuarioLoDejaFuera() {
        var admin = login(UserRole.ADMIN);
        var collector = login(UserRole.COBRADOR);
        assertThat(call(HttpMethod.PUT, "/api/v1/users/" + collector.user().getId() + "/status", admin.token(),
                Map.of("status", "SUSPENDED")).status()).isEqualTo(200);
        assertThat(refresh(collector.refreshToken()).status()).isEqualTo(401);
        assertThat(call(HttpMethod.GET, "/api/v1/loans", collector.token(), null).status()).isEqualTo(401);
    }

    @Test
    void variosIntentosFallidosBloqueanAunqueSeFalsifiqueLaIp() {
        User user = login(UserRole.OPERADOR).user();
        for (int i = 0; i < 5; i++) {
            attempt(user, "incorrecta", "10.0.0." + i);
        }
        assertThat(attempt(user, PASSWORD, "10.0.0.99").status()).isNotEqualTo(200);
    }

    @Test
    void elAltaDeUsuarioGuardaElTelefonoYExigeCambiarLaContrasena() {
        var admin = login(UserRole.ADMIN);
        String email = UUID.randomUUID() + "@prueba.local";
        Map<String, Object> request = Map.of("email", email, "password", PASSWORD, "fullName", "Nueva Persona",
                "role", "GERENTE", "phoneNumber", "9991112233");
        assertThat(call(HttpMethod.POST, "/api/v1/users", admin.token(), request).status()).isEqualTo(201);

        User stored = users.findByEmail(email).orElseThrow();
        assertThat(stored.getPhoneNumber()).isEqualTo("9991112233");
        assertThat(stored.getRequiresPasswordChange()).isTrue();
        assertThat(call(HttpMethod.POST, "/api/v1/users", admin.token(), Map.of("email", "b" + email, "password", PASSWORD.substring(0, 5),
                "fullName", "Otra", "role", "GERENTE")).status()).isEqualTo(400);
    }

    private Response attempt(User user, String password, String fakeIp) {
        return call(HttpMethod.POST, "/api/v1/auth/login", null, Map.of("email", user.getEmail(), "password", password),
                "X-Forwarded-For", fakeIp);
    }

    private Response refresh(String token) {
        return call(HttpMethod.POST, "/api/v1/auth/refresh", null, Map.of("refreshToken", token));
    }
}
