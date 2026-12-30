package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class SessionTest extends IntegrationTest {

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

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

    @Test
    void conContrasenaTemporalLaApiSoloPermiteCambiarla() {
        var session = login(UserRole.OPERADOR);
        User user = users.findByEmail(session.user().getEmail()).orElseThrow();
        user.setRequiresPasswordChange(true); // p. ej. un administrador la restableció con la sesión ya abierta
        users.save(user);

        for (String path : List.of("/api/v1/loans", "/api/v1/clients", "/api/v1/dashboard", "/api/v1/users")) {
            var blocked = call(HttpMethod.GET, path, session.token(), null);
            assertThat(blocked.status()).as(path).isEqualTo(403);
            assertThat(blocked.body().path("code").asText()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        }
        assertThat(call(HttpMethod.GET, "/api/v1/auth/me", session.token(), null).status()).isEqualTo(200);

        String chosen = UUID.randomUUID().toString();
        assertThat(call(HttpMethod.POST, "/api/v1/auth/change-password-authenticated", session.token(),
                Map.of("currentPassword", PASSWORD, "newPassword", chosen)).status()).isEqualTo(200);
        var again = call(HttpMethod.POST, "/api/v1/auth/login", null, Map.of("email", user.getEmail(), "password", chosen));
        assertThat(call(HttpMethod.GET, "/api/v1/loans", again.body().path("token").asText(), null).status()).isEqualTo(200);
    }

    @Test
    void cambiarElRolSurteEfectoSinEsperarAQueVenzaElToken() {
        var admin = login(UserRole.ADMIN);
        User user = users.findByEmail(admin.user().getEmail()).orElseThrow();
        user.setRole(UserRole.OPERADOR);
        users.save(user);
        assertThat(call(HttpMethod.GET, "/api/v1/users", admin.token(), null).status()).isEqualTo(403);
    }

    @Test
    void unTokenDeRenovacionUsadoALaVezSoloAbreUnaSesion() throws Exception {
        String value = login(UserRole.OPERADOR).refreshToken();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            java.util.concurrent.Callable<Integer> renew = () -> refresh(value).status();
            int opened = 0;
            for (var result : pool.invokeAll(java.util.Collections.nCopies(8, renew))) {
                opened += result.get() == 200 ? 1 : 0;
            }
            assertThat(opened).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void losRegistrosDeSesionIdentificanAlUsuarioSinEscribirSuCorreo(CapturedOutput output) {
        var session = login(UserRole.OPERADOR);
        var renewed = refresh(session.refreshToken());
        assertThat(renewed.status()).isEqualTo(200);
        call(HttpMethod.POST, "/api/v1/auth/logout", null,
                Map.of("refreshToken", renewed.body().path("refreshToken").asText()));
        call(HttpMethod.POST, "/api/v1/auth/logout-all", session.token(), null);

        assertThat(output.getAll())
                .contains("Rotating refresh token for user: " + session.user().getId())
                .doesNotContain(session.user().getEmail());
    }

    @Test
    void losTokensDeSesionNoSeGuardanEnClaro() {
        var session = login(UserRole.OPERADOR);
        List<String> stored = jdbc.queryForList("SELECT token FROM refresh_tokens WHERE user_id = ?", String.class,
                session.user().getId());
        assertThat(stored).containsExactly(sha256(session.refreshToken()));
        // Quien lea la base no puede usar lo que encuentre
        assertThat(refresh(stored.get(0)).status()).isEqualTo(401);
        assertThat(refresh(session.refreshToken()).status()).isEqualTo(200);
    }

    private static String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Response attempt(User user, String password, String fakeIp) {
        return call(HttpMethod.POST, "/api/v1/auth/login", null, Map.of("email", user.getEmail(), "password", password),
                "X-Forwarded-For", fakeIp);
    }

    private Response refresh(String token) {
        return call(HttpMethod.POST, "/api/v1/auth/refresh", null, Map.of("refreshToken", token));
    }
}
