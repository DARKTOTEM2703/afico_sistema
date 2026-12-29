package com.afico.integration;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.infrastructure.application.service.EmailService;
import com.afico.infrastructure.security.ClientIpResolver;
import com.afico.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PasswordRecoveryTest extends IntegrationTest {

    private static final String WEB_KEY = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void webKey(DynamicPropertyRegistry registry) {
        registry.add("app.security.web-proxy-key", () -> WEB_KEY);
    }

    @MockitoBean EmailService email;
    private final String ip = UUID.randomUUID().toString();

    @BeforeEach
    void elCorreoSale() {
        when(email.sendPasswordResetEmail(any(), any(), any())).thenReturn(true);
    }

    @Test
    void elEnlaceCambiaLaContrasenaUnaSolaVezYQuitaElBloqueo() {
        var session = login(UserRole.GERENTE);
        String address = session.user().getEmail();
        for (int i = 0; i < 5; i++) {
            signIn(address, "incorrecta");
        }
        assertThat(signIn(address, PASSWORD).status()).isEqualTo(429);

        assertThat(forgot(address).status()).isEqualTo(200);
        assertThat(call(HttpMethod.GET, "/api/v1/loans", session.token(), null).status())
                .as("pedir el enlace no cierra la sesión ni bloquea la cuenta").isEqualTo(200);

        String chosen = UUID.randomUUID().toString();
        var change = Map.of("token", sentToken(address), "newPassword", chosen);
        assertThat(call(HttpMethod.POST, "/api/v1/auth/change-password", null, change).status()).isEqualTo(200);
        assertThat(call(HttpMethod.POST, "/api/v1/auth/change-password", null, change).status()).isNotEqualTo(200);
        assertThat(signIn(address, chosen).status()).isEqualTo(200);
    }

    @Test
    void noRevelaSiLaCuentaExisteNiEscribeAQuienNoDebe() {
        var suspended = login(UserRole.COBRADOR).user();
        suspended.setStatus(User.UserStatus.SUSPENDED);
        users.save(suspended);
        var client = users.save(new User(UUID.randomUUID() + "@prueba.local", passwordEncoder.encode(PASSWORD),
                "Cliente", UserRole.CLIENT));

        var known = forgot(login(UserRole.OPERADOR).user().getEmail());
        for (String address : new String[]{UUID.randomUUID() + "@prueba.local", suspended.getEmail(), client.getEmail()}) {
            var response = forgot(address);
            assertThat(response.status()).isEqualTo(known.status());
            assertThat(response.body()).isEqualTo(known.body());
            verify(email, never()).sendPasswordResetEmail(eq(address), any(), any());
        }
    }

    @Test
    void noRepiteElCorreoEnseguidaSalvoQueNoHayaSalido() {
        String address = login(UserRole.OPERADOR).user().getEmail();
        when(email.sendPasswordResetEmail(eq(address), any(), any())).thenReturn(false, true);
        forgot(address);
        assertThat(users.findByEmail(address).orElseThrow().getMagicLinkToken()).isNull();
        forgot(address);
        forgot(address);
        verify(email, times(2)).sendPasswordResetEmail(eq(address), any(), any());
    }

    @Test
    void limitaLasSolicitudesPorIpYValidaElCorreo() {
        assertThat(forgot("no-es-correo").status()).isEqualTo(400);
        // Dos minutos de solicitudes como máximo: aunque cambie el minuto a media prueba, alguna se rechaza
        long rejected = IntStream.range(0, 11)
                .filter(i -> forgot(UUID.randomUUID() + "@prueba.local").status() == 429).count();
        assertThat(rejected).isPositive();
    }

    private String sentToken(String address) {
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(email).sendPasswordResetEmail(eq(address), any(), token.capture());
        return token.getValue();
    }

    /** Llega como desde la web, que informa la IP de la persona: cada prueba usa la suya. */
    private Response forgot(String address) {
        return call(HttpMethod.POST, "/api/v1/auth/forgot-password", null, Map.of("email", address),
                ClientIpResolver.WEB_KEY_HEADER, WEB_KEY, ClientIpResolver.CLIENT_IP_HEADER, ip);
    }

    private Response signIn(String address, String password) {
        return call(HttpMethod.POST, "/api/v1/auth/login", null, Map.of("email", address, "password", password));
    }
}
