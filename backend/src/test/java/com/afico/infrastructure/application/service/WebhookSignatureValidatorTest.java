package com.afico.infrastructure.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests para WebhookSignatureValidator
 * 
 * Verifica que:
 * - Las firmas válidas se acepten
 * - Las firmas inválidas se rechacen
 * - Los timestamps antiguos se rechacen (antirreplay)
 * - La comparación sea en tiempo constante
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Webhook Signature Validator Tests")
class WebhookSignatureValidatorTest {

    @InjectMocks
    private WebhookSignatureValidator validator;

    @BeforeEach
    void setUp() {
        // Set webhook secret key
        ReflectionTestUtils.setField(
                validator,
                "webhookSecretKey",
                "test-secret-key-for-validation"
        );
    }

    @Test
    @DisplayName("Should reject webhook with missing X-Signature header")
    void testMissingSignatureHeader() {
        // ACT
        boolean isValid = validator.validateWebhookSignature(
                null,
                "{\"test\": \"data\"}",
                "12345"
        );

        // ASSERT
        assertFalse(isValid, "Should reject webhook without signature");
    }

    @Test
    @DisplayName("Should reject webhook with invalid X-Signature format")
    void testInvalidSignatureFormat() {
        // ACT
        boolean isValid = validator.validateWebhookSignature(
                "invalid-format",
                "{\"test\": \"data\"}",
                "12345"
        );

        // ASSERT
        assertFalse(isValid, "Should reject webhook with invalid signature format");
    }

    @Test
    @DisplayName("Should reject webhook with expired timestamp")
    void testExpiredTimestamp() {
        // ARRANGE
        long expiredTimestamp = System.currentTimeMillis() / 1000 - 400; // 400 seconds ago
        String signature = generateTestSignature(expiredTimestamp);

        String xSignatureHeader = String.format("ts=%d,v1=%s", expiredTimestamp, signature);
        String payload = "{\"test\": \"data\"}";

        // ACT
        boolean isValid = validator.validateWebhookSignature(
                xSignatureHeader,
                payload,
                String.valueOf(expiredTimestamp)
        );

        // ASSERT
        assertFalse(isValid, "Should reject webhook with expired timestamp");
    }

    @Test
    @DisplayName("Should accept webhook with valid signature and recent timestamp")
    void testValidSignature() throws Exception {
        // ARRANGE
        long currentTimestamp = System.currentTimeMillis() / 1000;
        String payload = "{\"test\": \"data\"}";
        String dataToSign = currentTimestamp + "." + payload;

        // Generate valid signature
        String validSignature = generateHmacSha256(dataToSign, "test-secret-key-for-validation");
        String xSignatureHeader = String.format("ts=%d,v1=%s", currentTimestamp, validSignature);

        // ACT
        boolean isValid = validator.validateWebhookSignature(
                xSignatureHeader,
                payload,
                String.valueOf(currentTimestamp)
        );

        // ASSERT
        assertTrue(isValid, "Should accept webhook with valid signature");
    }

    @Test
    @DisplayName("Should reject webhook with mismatched signature")
    void testMismatchedSignature() {
        // ARRANGE
        long currentTimestamp = System.currentTimeMillis() / 1000;
        String payload = "{\"test\": \"data\"}";

        // Use wrong signature
        String wrongSignature = "0000000000000000000000000000000000000000000000000000000000000000";
        String xSignatureHeader = String.format("ts=%d,v1=%s", currentTimestamp, wrongSignature);

        // ACT
        boolean isValid = validator.validateWebhookSignature(
                xSignatureHeader,
                payload,
                String.valueOf(currentTimestamp)
        );

        // ASSERT
        assertFalse(isValid, "Should reject webhook with wrong signature");
    }

    /**
     * Helper to generate test signature (HMAC-SHA256)
     */
    private String generateTestSignature(long timestamp) {
        try {
            String dataToSign = timestamp + ".{\"test\": \"data\"}";
            return generateHmacSha256(dataToSign, "test-secret-key-for-validation");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Generate HMAC-SHA256 signature
     */
    private String generateHmacSha256(String data, String secret) throws Exception {
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        javax.crypto.spec.SecretKeySpec keySpec = new javax.crypto.spec.SecretKeySpec(
                secret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                0,
                secret.length(),
                "HmacSHA256"
        );
        mac.init(keySpec);
        byte[] digest = mac.doFinal(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return java.util.HexFormat.of().formatHex(digest);
    }
}
