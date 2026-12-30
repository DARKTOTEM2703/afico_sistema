package com.afico.infrastructure.adapter.out.payment;

import com.afico.application.dto.GatewayPayment.Status;
import com.afico.domain.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MercadoPagoGatewayTest {

    @ParameterizedTest
    @CsvSource({"approved,APPROVED", "pending,PENDING", "in_process,PENDING", "authorized,PENDING", "in_mediation,PENDING",
            "rejected,REJECTED", "cancelled,REJECTED", "refunded,REFUNDED", "charged_back,REFUNDED", "estado_nuevo,PENDING"})
    void soloApprovedCuentaComoDineroRecibido(String mercadoPago, Status expected) {
        assertThat(MercadoPagoGateway.statusFrom(mercadoPago)).isEqualTo(expected);
    }

    @Test
    void obtieneElPrestamoDeLaReferencia() {
        assertThat(MercadoPagoGateway.loanIdFrom("LOAN-42")).contains(42L);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "LOAN-", "LOAN-x", "42", "OTRO-42", "LOAN-99999999999999999999"})
    void ignoraReferenciasAjenas(String reference) {
        assertThat(MercadoPagoGateway.loanIdFrom(reference)).isEmpty();
    }

    @Test
    void sinCredencialesAvisaEnLugarDeLlamar() {
        var gateway = new MercadoPagoGateway("", "http://web", "http://api", "/afico-core");
        assertThat(gateway.isConfigured()).isFalse();
        assertThatThrownBy(() -> gateway.findPayment("1")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void soloUnRechazoDefinitivoAseguraQueNoHuboCargo() {
        for (int status : new int[]{400, 401, 422}) {
            org.junit.jupiter.api.Assertions.assertTrue(MercadoPagoGateway.isDefinitive(status));
        }
        for (int status : new int[]{408, 409, 500, 503}) {
            org.junit.jupiter.api.Assertions.assertFalse(MercadoPagoGateway.isDefinitive(status));
        }
    }
}
