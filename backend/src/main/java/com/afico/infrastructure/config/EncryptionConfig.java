package com.afico.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;

/**
 * Configuración de encriptación AES-256-GCM para datos sensibles
 * 
 * Usa PBKDF2 para derivar clave de contraseña + AES-256-GCM para encriptación
 * Los datos se guardan encriptados en la BD y se desencriptan al leer
 * 
 * SEGURIDAD:
 * - PBKDF2 iterations: 1000 (puede aumentarse si es necesario)
 * - GCM mode: Proporciona autenticación + confidencialidad
 * - IV único: Generado aleatoriamente por cada encriptación
 * - Tag de autenticación: Previene tampering
 */
@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty({"app.encryption.password", "app.encryption.salt"})
@Slf4j
public class EncryptionConfig {

    @Value("${app.encryption.password}")
    private String encryptionPassword;

    @Value("${app.encryption.salt}")
    private String encryptionSalt;

    @Value("${encryption.iterations:1000}")
    private int iterations;

    private static final int KEY_SIZE = 256; // AES-256
    private static final int GCM_IV_LENGTH = 12; // 96 bits
    private static final int GCM_TAG_LENGTH = 128; // 128 bits

    /**
     * Bean para encriptar/desencriptar strings con AES-256-GCM
     * Usado para: tokens de Mercado Pago, datos de tarjetas, PII
     */
    @Bean(name = "textEncryptor")
    public AES256GCMEncryptor textEncryptor() {
        AES256GCMEncryptor encryptor = new AES256GCMEncryptor(
                encryptionPassword,
                encryptionSalt,
                iterations
        );
        log.info("AES-256-GCM encryptor initialized - PBKDF2 iterations: {}", iterations);
        return encryptor;
    }

    /**
     * Encriptador AES-256-GCM con PBKDF2
     * 
     * FLUJO DE ENCRIPTACIÓN:
     * 1. Derivar clave de 256 bits usando PBKDF2(password, salt, iterations)
     * 2. Generar IV (initialization vector) aleatorio de 96 bits
     * 3. Encriptar plaintext con AES-256-GCM(clave, IV)
     * 4. Retornar: IV + Ciphertext + AuthTag (todo en Base64)
     * 
     * FLUJO DE DESENCRIPTACIÓN:
     * 1. Decodificar Base64
     * 2. Extraer IV (primeros 12 bytes)
     * 3. Extraer Ciphertext + AuthTag (resto)
     * 4. Derivar clave con PBKDF2 (mismos parámetros)
     * 5. Desencriptar con AES-256-GCM
     */
    public static class AES256GCMEncryptor {
        private final String password;
        private final String salt;
        private final int iterations;
        private final SecureRandom random;

        public AES256GCMEncryptor(String password, String salt, int iterations) {
            this.password = password;
            this.salt = salt;
            this.iterations = iterations;
            this.random = new SecureRandom();
        }

        /**
         * Encripta un string usando AES-256-GCM
         * 
         * @param plainText Texto a encriptar
         * @return Base64(IV + Ciphertext + AuthTag)
         */
        public String encrypt(String plainText) throws Exception {
            if (plainText == null || plainText.isBlank()) {
                return plainText;
            }

            // PASO 1: Derivar clave usando PBKDF2
            SecretKey secretKey = deriveKey();

            // PASO 2: Generar IV aleatorio (96 bits = 12 bytes)
            byte[] iv = new byte[GCM_IV_LENGTH];
            random.nextBytes(iv);

            // PASO 3: Crear cipher en modo GCM
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec);

            // PASO 4: Encriptar
            byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            // PASO 5: Combinar IV + Ciphertext + AuthTag
            // El AuthTag es parte de encryptedBytes (últimos 16 bytes)
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + encryptedBytes.length);
            buffer.put(iv);
            buffer.put(encryptedBytes);

            // PASO 6: Retornar como Base64
            return Base64.getEncoder().encodeToString(buffer.array());
        }

        /**
         * Desencripta un string previamente encriptado
         * 
         * @param encryptedText Base64(IV + Ciphertext + AuthTag)
         * @return Texto original
         */
        public String decrypt(String encryptedText) throws Exception {
            if (encryptedText == null || encryptedText.isBlank()) {
                return encryptedText;
            }

            try {
                // PASO 1: Derivar clave (mismos parámetros)
                SecretKey secretKey = deriveKey();

                // PASO 2: Decodificar Base64
                byte[] decodedBytes = Base64.getDecoder().decode(encryptedText);

                // PASO 3: Extraer IV y Ciphertext+AuthTag
                ByteBuffer buffer = ByteBuffer.wrap(decodedBytes);
                byte[] iv = new byte[GCM_IV_LENGTH];
                buffer.get(iv);

                byte[] ciphertext = new byte[buffer.remaining()];
                buffer.get(ciphertext);

                // PASO 4: Crear cipher en modo GCM
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
                cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);

                // PASO 5: Desencriptar
                byte[] plainBytes = cipher.doFinal(ciphertext);

                // PASO 6: Retornar como string
                return new String(plainBytes, StandardCharsets.UTF_8);

            } catch (Exception e) {
                throw new RuntimeException("Error desencriptando: " + e.getMessage(), e);
            }
        }

        /**
         * Deriva clave de 256 bits usando PBKDF2
         * 
         * Algoritmo: PBKDF2WithHmacSHA256
         * Iterations: 1000+ (configurable)
         * Output: 256 bits (32 bytes)
         */
        private SecretKey deriveKey() throws Exception {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");

            KeySpec spec = new PBEKeySpec(
                    password.toCharArray(),
                    salt.getBytes(StandardCharsets.UTF_8),
                    iterations,
                    KEY_SIZE
            );

            SecretKey tmp = factory.generateSecret(spec);
            return new SecretKeySpec(tmp.getEncoded(), 0, tmp.getEncoded().length, "AES");
        }
    }
}
