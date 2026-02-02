package com.afico.infrastructure.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Servicio para validar webhooks de Mercado Pago
 * 
 * Mercado Pago proporciona firma X-Signature en cada webhook
 * que permite verificar que el payload viene realmente de su servidor
 * 
 * Previene ataques donde alguien falsifica un webhook para marcar
 * un pago como aprobado sin dinero real
 */
@Service
@Slf4j
public class WebhookSignatureValidator {

    @Value("${mercadopago.webhook-secret-key:webhook-secret-key}")
    private String webhookSecretKey;

    /**
     * Valida la firma de un webhook de Mercado Pago
     * 
     * Mercado Pago envía X-Signature header con HMAC-SHA256 del payload
     * 
     * @param xSignatureHeader Valor del header X-Signature (ts=...,v1=...)
     * @param requestBody JSON del payload recibido
     * @param requestTimestamp Timestamp del webhook (del header X-MercadoPago-Request-Id)
     * @return true si la firma es válida, false si es inválida o expirada
     */
    public boolean validateWebhookSignature(
            String xSignatureHeader,
            String requestBody,
            String requestTimestamp) {

        if (xSignatureHeader == null || xSignatureHeader.isBlank()) {
            log.warn("X-Signature header is missing");
            return false;
        }

        try {
            // X-Signature tiene formato: ts=TIMESTAMP,v1=SIGNATURE
            String[] parts = xSignatureHeader.split(",");
            String timestamp = null;
            String signature = null;

            for (String part : parts) {
                if (part.startsWith("ts=")) {
                    timestamp = part.substring(3);
                } else if (part.startsWith("v1=")) {
                    signature = part.substring(3);
                }
            }

            if (timestamp == null || signature == null) {
                log.warn("Invalid X-Signature format");
                return false;
            }

            // Verificar que el timestamp no sea muy antiguo (antirreplay)
            long signatureTime = Long.parseLong(timestamp);
            long currentTime = System.currentTimeMillis() / 1000;
            long timeDiff = currentTime - signatureTime;

            if (timeDiff > 300) { // 5 minutos de tolerancia
                log.warn("Webhook signature expired. Time diff: {} seconds", timeDiff);
                return false;
            }

            // Reconstruir la firma esperada
            String dataToSign = timestamp + "." + requestBody;
            String expectedSignature = generateSignature(dataToSign, webhookSecretKey);

            // Comparar firmas (constant-time comparison para evitar timing attacks)
            boolean isValid = constantTimeEquals(signature, expectedSignature);

            if (!isValid) {
                log.warn("Webhook signature mismatch. Expected: {}, Got: {}",
                        expectedSignature, signature);
            }

            return isValid;

        } catch (NumberFormatException e) {
            log.error("Invalid timestamp in X-Signature: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("Error validating webhook signature: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Genera firma HMAC-SHA256
     * 
     * @param data Datos a firmar
     * @param secret Clave secreta
     * @return Firma en hex
     */
    private String generateSignature(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec keySpec = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                0,
                secret.length(),
                "HmacSHA256"
        );
        mac.init(keySpec);
        byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    /**
     * Compara dos strings en tiempo constante
     * Evita timing attacks donde alguien puede saber partes de la firma
     * 
     * @param a Primera firma
     * @param b Segunda firma
     * @return true si son iguales
     */
    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return a == b;
        }

        byte[] aBytes = a.getBytes(StandardCharsets.UTF_8);
        byte[] bBytes = b.getBytes(StandardCharsets.UTF_8);

        int result = 0;
        if (aBytes.length != bBytes.length) {
            return false;
        }

        for (int i = 0; i < aBytes.length; i++) {
            result |= aBytes[i] ^ bBytes[i];
        }

        return result == 0;
    }
}
