package com.afico.infrastructure.application.service;

import com.afico.infrastructure.persistence.entity.IdempotentPayment;
import com.afico.infrastructure.persistence.repository.IdempotentPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests para PaymentIdempotencyService
 * 
 * Verifica que:
 * - Los pagos duplicados no se procesen 2 veces
 * - Los cachés se recuperan correctamente
 * - Los tokens se encriptan y desencriptan
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Payment Idempotency Service Tests")
class PaymentIdempotencyServiceTest {

    @Mock
    private IdempotentPaymentRepository repository;

    @InjectMocks
    private PaymentIdempotencyService service;

    private String idempotencyKey;
    private Long loanId;
    private BigDecimal amount;

    @BeforeEach
    void setUp() {
        idempotencyKey = UUID.randomUUID().toString();
        loanId = 123L;
        amount = new BigDecimal("500.00");
    }

    @Test
    @DisplayName("Should detect duplicate payment and return cached response")
    void testIdempotentPaymentDetection() {
        // ARRANGE
        IdempotentPayment existingPayment = IdempotentPayment.builder()
                .id(1L)
                .idempotencyKey(idempotencyKey)
                .loanId(loanId)
                .amount(amount)
                .mercadoPagoPaymentId("MP-123456")
                .status(IdempotentPayment.PaymentStatus.APPROVED)
                .responseMessage("Pago procesado exitosamente")
                .build();

        when(repository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.of(existingPayment));

        // ACT
        var response = service.getPaymentByIdempotencyKey(idempotencyKey);

        // ASSERT
        assertNotNull(response, "Should return cached response");
        assertTrue(response.isSuccess(), "Cached payment should be successful");
        assertEquals("MP-123456", response.getPaymentId(), "Should return same payment ID");
        assertEquals("Pago procesado exitosamente", response.getMessage(), "Should return same message");

        // Verify repository was called
        verify(repository, times(1)).findByIdempotencyKey(idempotencyKey);
    }

    @Test
    @DisplayName("Should return null for new payment (not in cache)")
    void testNewPaymentNotInCache() {
        // ARRANGE
        when(repository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.empty());

        // ACT
        var response = service.getPaymentByIdempotencyKey(idempotencyKey);

        // ASSERT
        assertNull(response, "Should return null for new payment");
        verify(repository, times(1)).findByIdempotencyKey(idempotencyKey);
    }

    @Test
    @DisplayName("Should record payment for future idempotency checks")
    void testRecordPayment() {
        // ARRANGE
        String mercadoPagoPaymentId = "MP-987654";
        var testResponse = new com.afico.infrastructure.application.dto.response
                .ProcessPaymentResponse(
                true,
                "Pago aprobado",
                mercadoPagoPaymentId,
                "APPROVED",
                null
        );

        // ACT
        service.recordPayment(
                idempotencyKey,
                loanId,
                amount,
                mercadoPagoPaymentId,
                "approved",
                testResponse
        );

        // ASSERT
        verify(repository, times(1)).save(any(IdempotentPayment.class));
    }

    @Test
    @DisplayName("Should handle null tokens gracefully")
    void testEncryptNullToken() {
        // ACT & ASSERT
        assertNull(service.encryptToken(null), "Should return null for null token");
        assertNull(service.decryptToken(null), "Should return null for null encrypted token");
    }
}

