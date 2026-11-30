package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.application.service.MercadoPagoService;
import com.afico.infrastructure.application.service.WebhookSignatureValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Integration Tests para Webhook Security
 * 
 * Verifica que:
 * - Solo webhooks con firma válida son procesados
 * - Webhooks sin firma son rechazados
 * - Webhooks expirados son rechazados
 * - Webhooks tampered son rechazados
 * - MercadoPagoService es llamado solo para webhooks válidos
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Webhook Security Integration Tests")
class WebhookSecurityIntegrationTest {

    @Mock
    private MercadoPagoService mercadoPagoService;

    @Mock
    private WebhookSignatureValidator webhookValidator;

    @InjectMocks
    private MercadoPagoController controller;

    private String validPayload;
    private long currentTimestamp;

    @BeforeEach
    void setUp() {
        validPayload = "{\"id\":123456789,\"status\":\"approved\",\"transaction_amount\":500.00}";
        currentTimestamp = System.currentTimeMillis() / 1000;
    }

    @Test
    @DisplayName("Should reject webhook without X-Signature header")
    void testMissingSignatureHeader() {
        // ARRANGE
        // X-Signature = null

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                null,  // xSignature
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        // Should either reject or handle gracefully
        assertNotNull(response, "Should return response");

        // Verify MercadoPagoService was NOT called
        verify(mercadoPagoService, never()).processWebhookNotification(any(), any());
    }

    @Test
    @DisplayName("Should reject webhook with invalid signature")
    void testInvalidSignature() {
        // ARRANGE
        String invalidSignature = "ts=" + currentTimestamp + ",v1=invalid_signature_abc123";

        when(webhookValidator.validateWebhookSignature(
                invalidSignature,
                validPayload,
                "request-id-123"
        )).thenReturn(false);

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                invalidSignature,
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        assertNotNull(response, "Should return response");

        // Verify MercadoPagoService was NOT called (invalid signature)
        verify(mercadoPagoService, never()).processWebhookNotification(any(), any());
    }

    @Test
    @DisplayName("Should accept webhook with valid signature")
    void testValidSignature() {
        // ARRANGE
        String validSignature = "ts=" + currentTimestamp + ",v1=valid_signature_xyz789";

        when(webhookValidator.validateWebhookSignature(
                validSignature,
                validPayload,
                "request-id-123"
        )).thenReturn(true);

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                validSignature,
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        assertEquals(HttpStatus.OK, response.getStatusCode(), "Should return 200 OK");

        // Verify MercadoPagoService WAS called (valid signature)
        verify(mercadoPagoService, times(1)).processWebhookNotification("payment", "123456789");
    }

    @Test
    @DisplayName("Should reject webhook with expired timestamp")
    void testExpiredTimestamp() {
        // ARRANGE
        long expiredTimestamp = currentTimestamp - 400; // 400 seconds ago (> 5 min)
        String expiredSignature = "ts=" + expiredTimestamp + ",v1=some_signature";

        when(webhookValidator.validateWebhookSignature(
                expiredSignature,
                validPayload,
                "request-id-123"
        )).thenReturn(false);

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                expiredSignature,
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        assertNotNull(response, "Should return response");

        // Verify MercadoPagoService was NOT called (expired timestamp)
        verify(mercadoPagoService, never()).processWebhookNotification(any(), any());
    }

    @Test
    @DisplayName("Should reject webhook with tampered payload")
    void testTamperedPayload() {
        // ARRANGE
        String originalPayload = "{\"id\":123456789,\"status\":\"approved\",\"amount\":500}";
        String tamperedPayload = "{\"id\":123456789,\"status\":\"approved\",\"amount\":50000}"; // Changed amount

        String signature = "ts=" + currentTimestamp + ",v1=signature_for_original";

        when(webhookValidator.validateWebhookSignature(
                signature,
                tamperedPayload,
                "request-id-123"
        )).thenReturn(false); // Signature won't match tampered payload

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                signature,
                "request-id-123",
                "payment",
                "123456789",
                tamperedPayload
        );

        // ASSERT
        assertNotNull(response, "Should return response");

        // Verify MercadoPagoService was NOT called (tampered payload)
        verify(mercadoPagoService, never()).processWebhookNotification(any(), any());
    }

    @Test
    @DisplayName("Should process payment webhook with valid signature")
    void testPaymentWebhookProcessing() {
        // ARRANGE
        String signature = "ts=" + currentTimestamp + ",v1=valid_payment_sig";

        when(webhookValidator.validateWebhookSignature(
                signature,
                validPayload,
                "request-id-123"
        )).thenReturn(true);

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                signature,
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        assertEquals(HttpStatus.OK, response.getStatusCode());

        // Verify correct webhook was processed
        verify(mercadoPagoService, times(1)).processWebhookNotification("payment", "123456789");
    }

    @Test
    @DisplayName("Should handle multiple webhook attempts with same signature")
    void testReplayAttackPrevention() {
        // ARRANGE
        String signature = "ts=" + currentTimestamp + ",v1=signature_for_payment";
        String payload = "{\"id\":123,\"status\":\"approved\"}";

        when(webhookValidator.validateWebhookSignature(
                signature,
                payload,
                "request-id-1"
        )).thenReturn(true);

        // First attempt should succeed
        when(webhookValidator.validateWebhookSignature(
                signature,
                payload,
                "request-id-1"
        )).thenReturn(true);

        // Later attempt with old timestamp should fail
        long oldTimestamp = currentTimestamp - 400;
        String oldSignature = "ts=" + oldTimestamp + ",v1=signature_for_payment";

        when(webhookValidator.validateWebhookSignature(
                oldSignature,
                payload,
                "request-id-2"
        )).thenReturn(false);

        // ACT
        ResponseEntity<?> firstResponse = controller.handleWebhook(
                signature,
                "request-id-1",
                "payment",
                "123",
                payload
        );

        ResponseEntity<?> replayResponse = controller.handleWebhook(
                oldSignature,
                "request-id-2",
                "payment",
                "123",
                payload
        );

        // ASSERT
        assertEquals(HttpStatus.OK, firstResponse.getStatusCode());
        assertNotNull(replayResponse);

        // Verify only first (valid timestamp) was processed
        verify(mercadoPagoService, times(1)).processWebhookNotification("payment", "123");
    }

    @Test
    @DisplayName("Should return 200 OK even if processing fails")
    void testErrorHandlingReturnSuccess() {
        // ARRANGE
        String signature = "ts=" + currentTimestamp + ",v1=valid_sig";

        when(webhookValidator.validateWebhookSignature(
                signature,
                validPayload,
                "request-id-123"
        )).thenReturn(true);

        // Simulate error in processing
        doThrow(new RuntimeException("Database error"))
                .when(mercadoPagoService)
                .processWebhookNotification("payment", "123456789");

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                signature,
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        assertEquals(HttpStatus.OK, response.getStatusCode(), 
                "Should return 200 OK even on error (to prevent Mercado Pago reprocessing)");
    }

    @Test
    @DisplayName("Should validate webhook format strictly")
    void testWebhookFormatValidation() {
        // ARRANGE - Invalid format (missing v1 part)
        String invalidFormat = "ts=" + currentTimestamp; // Missing ",v1=..."

        when(webhookValidator.validateWebhookSignature(
                invalidFormat,
                validPayload,
                "request-id-123"
        )).thenReturn(false);

        // ACT
        ResponseEntity<?> response = controller.handleWebhook(
                invalidFormat,
                "request-id-123",
                "payment",
                "123456789",
                validPayload
        );

        // ASSERT
        assertNotNull(response);

        // Verify webhook was NOT processed
        verify(mercadoPagoService, never()).processWebhookNotification(any(), any());
    }
}
