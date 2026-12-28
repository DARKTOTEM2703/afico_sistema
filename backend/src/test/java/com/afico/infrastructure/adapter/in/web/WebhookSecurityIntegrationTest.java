package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.application.service.MercadoPagoService;
import com.afico.infrastructure.application.service.WebhookSignatureValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Qué notificaciones se atienden. El recorrido completo con la base está en integration/OnlinePaymentTest. */
@ExtendWith(MockitoExtension.class)
class WebhookSecurityIntegrationTest {

    @Mock MercadoPagoService mercadoPago;
    @Mock WebhookSignatureValidator signature;
    @InjectMocks MercadoPagoController controller;

    @Test
    void firmaInvalida_401() {
        assertThat(controller.webhook("x", "r", "1", "payment", null).getStatusCode().value()).isEqualTo(401);
        verifyNoInteractions(mercadoPago);
    }

    @Test
    void usaElIdFirmadoDeLaUrlYNoElDelCuerpo() throws Exception {
        when(signature.isValid("s", "r", "1")).thenReturn(true);
        JsonNode body = new ObjectMapper().readTree("{\"type\":\"payment\",\"data\":{\"id\":\"999\"}}");
        assertThat(controller.webhook("s", "r", "1", null, body).getStatusCode().value()).isEqualTo(200);
        verify(mercadoPago).syncPayment("1");
    }

    @Test
    void otrosTemasYIdsInvalidosSeIgnoran() {
        when(signature.isValid("s", "r", "1")).thenReturn(true);
        when(signature.isValid("s", "r", "../x")).thenReturn(true);
        assertThat(controller.webhook("s", "r", "1", "merchant_order", null).getStatusCode().value()).isEqualTo(200);
        assertThat(controller.webhook("s", "r", "../x", "payment", null).getStatusCode().value()).isEqualTo(200);
        verifyNoInteractions(mercadoPago);
    }
}
