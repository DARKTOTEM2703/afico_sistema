package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.GatewayPayment;
import com.afico.application.dto.GatewayPayment.Status;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.out.PaymentGatewayPort;
import com.afico.application.port.out.PaymentGatewayPort.CardCharge;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.exception.PaymentGatewayException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Loan;
import com.afico.infrastructure.application.service.MercadoPagoService;
import com.afico.infrastructure.application.service.PaymentIdempotencyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Casos difíciles del cobro con tarjeta: qué pasa cuando algo falla a la mitad. */
@ExtendWith(MockitoExtension.class)
class MercadoPagoPaymentFlowTest {

    private static final CardCharge CHARGE =
            new CardCharge(1L, new BigDecimal("100"), "tok", "visa", 1, "a@prueba.local", "Ana Pérez");

    @Mock PaymentGatewayPort gateway;
    @Mock ProcessPaymentUseCase processPayment;
    @Mock PaymentIdempotencyService idempotency;
    @Mock SaveLoanPort loans;
    @InjectMocks MercadoPagoService service;

    @Test
    void siYaSeCobroUnFalloLocalNoSeReportaComoPagoFallido() {
        payable();
        when(gateway.charge(CHARGE, "k")).thenReturn(payment(Status.APPROVED));
        when(processPayment.syncGatewayPayment(any())).thenThrow(new IllegalStateException("base caída"));

        assertThat(service.chargeCard(CHARGE, "k").isSuccess()).isTrue();
        verify(idempotency).complete(eq("k"), eq("9"), any());
    }

    @Test
    void siNoSeSabeSiSeCobroLaClaveQuedaPendiente() {
        payable();
        when(gateway.charge(CHARGE, "k")).thenThrow(new PaymentGatewayException("tiempo agotado", false, null));

        assertThatThrownBy(() -> service.chargeCard(CHARGE, "k")).isInstanceOf(PaymentGatewayException.class);
        verify(idempotency, never()).fail(any(), any());
    }

    @Test
    void siConstaQueNoSeCobroLaClaveQuedaFallida() {
        payable();
        when(gateway.charge(CHARGE, "k")).thenThrow(new PaymentGatewayException("tarjeta inválida", true, null));

        assertThatThrownBy(() -> service.chargeCard(CHARGE, "k")).isInstanceOf(PaymentGatewayException.class);
        verify(idempotency).fail(eq("k"), any());
    }

    @Test
    void unaNotificacionDeUnPrestamoInexistenteNoProvocaReintentosSinFin() {
        when(gateway.findPayment("9")).thenReturn(Optional.of(payment(Status.APPROVED)));
        when(processPayment.syncGatewayPayment(any())).thenThrow(new ResourceNotFoundException("no existe"));

        assertThatCode(() -> service.syncPayment("9")).doesNotThrowAnyException();
    }

    private void payable() {
        Loan loan = new Loan(1L, new BigDecimal("1000"), BigDecimal.ZERO, "DAILY", 10, LocalDate.of(2026, 1, 5));
        loan.setStatus("ACTIVE");
        when(loans.findById(1L)).thenReturn(Optional.of(loan));
        when(idempotency.reserve("k", 1L, CHARGE.amount())).thenReturn(Optional.empty());
    }

    private static GatewayPayment payment(Status status) {
        return new GatewayPayment("9", 1L, status, "accredited", CHARGE.amount(), BigDecimal.ZERO);
    }
}
