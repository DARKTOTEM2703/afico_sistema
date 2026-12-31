package com.afico.infrastructure.adapter.out.payment;

import com.afico.application.port.out.PaymentGatewayPort;
import com.afico.application.port.out.PaymentGatewayPort.CardCharge;
import com.afico.application.port.out.PaymentGatewayPort.CheckoutRequest;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.infrastructure.adapter.in.web.MercadoPagoController;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.PreferenceClient;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

/** En simulación ninguna operación puede llegar a dinero real. No hay red: el SDK está sustituido. */
class SimulationLockTest {

    private static final CardCharge CHARGE =
            new CardCharge(1L, new BigDecimal("100"), "tok", "visa", 1, "a@prueba.local", "Ana Ejemplo");
    private static final CheckoutRequest CHECKOUT =
            new CheckoutRequest(1L, new BigDecimal("100"), "Cuota", "a@prueba.local", "Ana Ejemplo");

    private static MercadoPagoGateway gateway(String token) {
        return new MercadoPagoGateway(token, "http://web.local", "http://api.local", "");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"APP_USR-ejemplo", "test-ejemplo", " TEST-ejemplo", "PROD-ejemplo", "TEST"})
    void sinCredencialDePruebaNiSiquieraSeCreaUnClienteDeLaPasarela(String token) {
        try (MockedConstruction<PaymentClient> payments = mockConstruction(PaymentClient.class);
             MockedConstruction<PreferenceClient> preferences = mockConstruction(PreferenceClient.class)) {
            MercadoPagoGateway gateway = gateway(token);

            assertThat(gateway.isConfigured()).isFalse();
            assertThatThrownBy(() -> gateway.charge(CHARGE, "k")).isInstanceOf(BusinessRuleException.class);
            assertThatThrownBy(() -> gateway.createCheckout(CHECKOUT)).isInstanceOf(BusinessRuleException.class);
            assertThatThrownBy(() -> gateway.findPayment("1")).isInstanceOf(BusinessRuleException.class);
            assertThat(payments.constructed()).isEmpty();
            assertThat(preferences.constructed()).isEmpty();
        }
    }

    @Test
    void elSandboxSigueFuncionandoYComparteElEnlaceDePruebas() {
        Preference preference = mock(Preference.class);
        when(preference.getId()).thenReturn("pref");
        when(preference.getInitPoint()).thenReturn("https://pasarela.example/real");
        when(preference.getSandboxInitPoint()).thenReturn("https://pasarela.example/sandbox");
        Payment approved = mock(Payment.class);
        when(approved.getId()).thenReturn(9L);
        when(approved.getStatus()).thenReturn("approved");
        when(approved.getTransactionAmount()).thenReturn(new BigDecimal("100"));
        try (var payments = mockConstruction(PaymentClient.class,
                     (client, context) -> when(client.create(any(), any())).thenReturn(approved));
             var preferences = mockConstruction(PreferenceClient.class,
                     (client, context) -> when(client.create(any(), any())).thenReturn(preference))) {
            MercadoPagoGateway gateway = gateway("TEST-ejemplo");

            assertThat(gateway.createCheckout(CHECKOUT).url()).isEqualTo("https://pasarela.example/sandbox");
            assertThat(gateway.charge(CHARGE, "k").id()).isEqualTo("9");
        }
    }

    @Test
    void unaClavePublicaQueNoSeaDePruebaNoSaleDelServidor() {
        var controller = new MercadoPagoController(null, null);
        ReflectionTestUtils.setField(controller, "publicKey", "APP_USR-ejemplo");

        assertThat(controller.publicKey()).containsEntry("configured", false).containsEntry("publicKey", "");
    }

    @Test
    void laPasarelaNoTieneOperacionesDeReembolsoNiTransferencia() {
        assertThat(Arrays.stream(PaymentGatewayPort.class.getDeclaredMethods()).map(Method::getName))
                .containsExactlyInAnyOrder("isConfigured", "createCheckout", "charge", "findPayment");
    }

    @Test
    void soloElAdaptadorDeLaPasarelaUsaElSdk() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            assertThat(files.filter(f -> f.toString().endsWith(".java")).filter(f -> {
                try {
                    return Files.readString(f).contains("import com.mercadopago");
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).map(f -> f.getFileName().toString()))
                    .containsExactly("MercadoPagoGateway.java");
        }
    }
}
