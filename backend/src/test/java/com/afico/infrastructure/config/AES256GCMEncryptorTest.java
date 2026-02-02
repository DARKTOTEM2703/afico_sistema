package com.afico.infrastructure.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests para AES-256-GCM Encryption
 * 
 * Verifica que:
 * - Encriptación y desencriptación funcionan correctamente
 * - IV es único por encriptación (no determinístico)
 * - Tampering es detectado (GCM authentication tag)
 * - Null/empty strings son manejados gracefully
 * - Performance es aceptable
 */
@DisplayName("AES-256-GCM Encryption Tests")
class AES256GCMEncryptorTest {

    private EncryptionConfig.AES256GCMEncryptor encryptor;

    @BeforeEach
    void setUp() {
        encryptor = new EncryptionConfig.AES256GCMEncryptor(
                "test-password-12345",
                "test-salt-98765",
                1000
        );
    }

    @Test
    @DisplayName("Should encrypt and decrypt text correctly")
    void testEncryptDecryptRoundTrip() throws Exception {
        // ARRANGE
        String plainText = "4075595716483764"; // Test Visa card

        // ACT
        String encrypted = encryptor.encrypt(plainText);
        String decrypted = encryptor.decrypt(encrypted);

        // ASSERT
        assertNotNull(encrypted, "Encrypted text should not be null");
        assertNotEquals(plainText, encrypted, "Encrypted text should differ from plaintext");
        assertEquals(plainText, decrypted, "Decrypted should match original");
    }

    @Test
    @DisplayName("Should generate unique IV for each encryption")
    void testUniqueIVPerEncryption() throws Exception {
        // ARRANGE
        String plainText = "4075595716483764";

        // ACT - Encrypt same text twice
        String encrypted1 = encryptor.encrypt(plainText);
        String encrypted2 = encryptor.encrypt(plainText);

        // ASSERT
        assertNotEquals(encrypted1, encrypted2, "Two encryptions of same text should differ (different IV)");

        // Both should decrypt to same plaintext
        String decrypted1 = encryptor.decrypt(encrypted1);
        String decrypted2 = encryptor.decrypt(encrypted2);

        assertEquals(plainText, decrypted1, "First decryption should match");
        assertEquals(plainText, decrypted2, "Second decryption should match");
    }

    @Test
    @DisplayName("Should handle null plaintext gracefully")
    void testEncryptNullText() throws Exception {
        // ACT & ASSERT
        assertNull(encryptor.encrypt(null), "Null input should return null");
    }

    @Test
    @DisplayName("Should handle empty plaintext gracefully")
    void testEncryptEmptyText() throws Exception {
        // ACT & ASSERT
        assertEquals("", encryptor.encrypt(""), "Empty input should return empty");
    }

    @Test
    @DisplayName("Should handle null decryption gracefully")
    void testDecryptNullText() throws Exception {
        // ACT & ASSERT
        assertNull(encryptor.decrypt(null), "Null input should return null");
    }

    @Test
    @DisplayName("Should handle empty decryption gracefully")
    void testDecryptEmptyText() throws Exception {
        // ACT & ASSERT
        assertEquals("", encryptor.decrypt(""), "Empty input should return empty");
    }

    @Test
    @DisplayName("Should detect tampering in ciphertext")
    void testTamperingDetection() throws Exception {
        // ARRANGE
        String plainText = "4075595716483764";
        String encrypted = encryptor.encrypt(plainText);

        // Modify the encrypted text (simulate tampering)
        String tampered = encrypted.substring(0, encrypted.length() - 1) + "X";

        // ACT & ASSERT
        assertThrows(RuntimeException.class, () -> {
            encryptor.decrypt(tampered);
        }, "Should throw exception when ciphertext is tampered");
    }

    @Test
    @DisplayName("Should reject decryption with wrong password")
    void testWrongPasswordDecryption() throws Exception {
        // ARRANGE
        String plainText = "4075595716483764";
        String encrypted = encryptor.encrypt(plainText);

        // Create new encryptor with different password
        EncryptionConfig.AES256GCMEncryptor wrongPasswordEncryptor =
                new EncryptionConfig.AES256GCMEncryptor(
                        "wrong-password",
                        "test-salt-98765",
                        1000
                );

        // ACT & ASSERT
        assertThrows(RuntimeException.class, () -> {
            wrongPasswordEncryptor.decrypt(encrypted);
        }, "Should fail decryption with wrong password");
    }

    @Test
    @DisplayName("Should encrypt long texts correctly")
    void testLongTextEncryption() throws Exception {
        // ARRANGE
        String longText = "This is a very long text that should be encrypted. ".repeat(100); // ~5KB

        // ACT
        String encrypted = encryptor.encrypt(longText);
        String decrypted = encryptor.decrypt(encrypted);

        // ASSERT
        assertEquals(longText, decrypted, "Long text should decrypt correctly");
    }

    @Test
    @DisplayName("Should encrypt special characters correctly")
    void testSpecialCharactersEncryption() throws Exception {
        // ARRANGE
        String specialText = "Test@123!#$%^&*()_+-=[]{}|;:',.<>?/~`";

        // ACT
        String encrypted = encryptor.encrypt(specialText);
        String decrypted = encryptor.decrypt(encrypted);

        // ASSERT
        assertEquals(specialText, decrypted, "Special characters should be preserved");
    }

    @Test
    @DisplayName("Should encrypt unicode characters correctly")
    void testUnicodeEncryption() throws Exception {
        // ARRANGE
        String unicodeText = "¡Hola! 你好 مرحبا 🔐🔒";

        // ACT
        String encrypted = encryptor.encrypt(unicodeText);
        String decrypted = encryptor.decrypt(encrypted);

        // ASSERT
        assertEquals(unicodeText, decrypted, "Unicode should be preserved");
    }

    @Test
    @DisplayName("Should encrypt card tokens securely")
    void testCardTokenEncryption() throws Exception {
        // ARRANGE
        String visa = "4075595716483764";
        String mastercard = "5474925432670366";
        String amex = "374245455400126";

        // ACT & ASSERT
        for (String cardToken : new String[]{visa, mastercard, amex}) {
            String encrypted = encryptor.encrypt(cardToken);
            String decrypted = encryptor.decrypt(encrypted);

            assertEquals(cardToken, decrypted, "Card token should round-trip correctly");
            assertNotEquals(cardToken, encrypted, "Card token should be encrypted");
            assertTrue(encrypted.length() > cardToken.length(), 
                    "Encrypted should be larger (IV + tag overhead)");
        }
    }

    @Test
    @DisplayName("Should have reasonable performance")
    void testPerformance() throws Exception {
        // ARRANGE
        String plainText = "4075595716483764";
        long startTime;
        long endTime;
        long duration;

        // ACT - Encrypt
        startTime = System.currentTimeMillis();
        String encrypted = encryptor.encrypt(plainText);
        endTime = System.currentTimeMillis();
        duration = endTime - startTime;

        // ASSERT encryption is fast
        assertTrue(duration < 100, "Encryption should complete in < 100ms, took: " + duration + "ms");

        // ACT - Decrypt
        startTime = System.currentTimeMillis();
        String decrypted = encryptor.decrypt(encrypted);
        endTime = System.currentTimeMillis();
        duration = endTime - startTime;

        // ASSERT decryption is fast
        assertTrue(duration < 100, "Decryption should complete in < 100ms, took: " + duration + "ms");
        assertEquals(plainText, decrypted);
    }
}
