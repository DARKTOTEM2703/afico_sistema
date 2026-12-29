package com.afico.infrastructure.service;

import com.afico.domain.exception.ConflictException;
import com.afico.infrastructure.adapter.in.web.dto.response.ProcessPaymentResponse;
import com.afico.infrastructure.adapter.out.persistence.entity.IdempotentPayment;
import com.afico.infrastructure.adapter.out.persistence.entity.IdempotentPayment.PaymentStatus;
import com.afico.infrastructure.adapter.out.persistence.repository.IdempotentPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentIdempotencyServiceTest {

    private static final BigDecimal AMOUNT = new BigDecimal("500.00");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 5, 12, 0);

    @Mock IdempotentPaymentRepository repository;
    PaymentIdempotencyService service;

    @BeforeEach
    void setUp() {
        service = new PaymentIdempotencyService(repository, Clock.fixed(Instant.parse("2026-01-05T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void claveNuevaSeReservaYSePuedeCobrar() {
        when(repository.insertIfAbsent("k", 1L, AMOUNT, NOW)).thenReturn(1);
        assertThat(service.reserve("k", 1L, AMOUNT)).isEmpty();
    }

    @Test
    void claveTerminadaDevuelveLaRespuestaOriginal() {
        existing(PaymentStatus.APPROVED, "777", AMOUNT);
        assertThat(service.reserve("k", 1L, AMOUNT)).get()
                .extracting(ProcessPaymentResponse::isSuccess, ProcessPaymentResponse::getPaymentId)
                .containsExactly(true, "777");
    }

    @Test
    void unCobroPendienteEnLaPasarelaNoSeVuelveACobrar() {
        existing(PaymentStatus.PENDING, "777", AMOUNT);
        assertThat(service.reserve("k", 1L, AMOUNT)).isPresent();
    }

    @Test
    void claveEnProcesoSeRechazaYAbandonadaSeRetoma() {
        existing(PaymentStatus.PENDING, null, AMOUNT);
        when(repository.takeOver("k", NOW, NOW.minusMinutes(2))).thenReturn(0, 1);
        assertThatThrownBy(() -> service.reserve("k", 1L, AMOUNT)).isInstanceOf(ConflictException.class);
        assertThat(service.reserve("k", 1L, AMOUNT)).isEmpty();
    }

    @Test
    void laMismaClaveConOtroMontoEsConflicto() {
        existing(PaymentStatus.APPROVED, "777", new BigDecimal("1.00"));
        assertThatThrownBy(() -> service.reserve("k", 1L, AMOUNT)).isInstanceOf(ConflictException.class);
    }

    private void existing(PaymentStatus status, String paymentId, BigDecimal amount) {
        when(repository.insertIfAbsent(eq("k"), any(), any(), any())).thenReturn(0);
        when(repository.findByIdempotencyKey("k")).thenReturn(Optional.of(IdempotentPayment.builder()
                .idempotencyKey("k").loanId(1L).amount(amount).status(status).mercadoPagoPaymentId(paymentId).build()));
    }
}
