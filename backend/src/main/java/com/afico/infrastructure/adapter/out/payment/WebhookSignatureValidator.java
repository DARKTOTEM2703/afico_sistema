package com.afico.infrastructure.adapter.out.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Verifica que una notificación viene de Mercado Pago.
 *
 * Encabezado: {@code x-signature: ts=<marca de tiempo>,v1=<HMAC-SHA256 en hex>}.
 * Texto firmado: {@code id:<data.id>;request-id:<x-request-id>;ts:<ts>;}, omitiendo las partes ausentes.
 * Es el mismo cálculo que hace el SDK oficial (com.mercadopago, WebhookSignatureValidator).
 *
 * No se valida la antigüedad: Mercado Pago reintenta durante horas, y repetir una notificación es inocuo
 * porque el pago se vuelve a consultar en su API y su registro es idempotente.
 */
@Slf4j
@Component
public class WebhookSignatureValidator {

    private final String secret;

    public WebhookSignatureValidator(@Value("${mercadopago.webhook.secret-key:}") String secret) {
        this.secret = secret;
    }

    public boolean isValid(String signatureHeader, String requestId, String dataId) {
        if (secret == null || secret.isBlank()) {
            log.error("Webhook rechazado: falta configurar MERCADOPAGO_WEBHOOK_SECRET_KEY");
            return false;
        }
        String ts = part(signatureHeader, "ts");
        String received = part(signatureHeader, "v1");
        if (ts == null || received == null) {
            return false;
        }
        // Comparación en tiempo constante; nunca se registra la firma esperada
        return MessageDigest.isEqual(
                sign(manifest(dataId, requestId, ts)).getBytes(StandardCharsets.US_ASCII),
                received.getBytes(StandardCharsets.US_ASCII));
    }

    private static String manifest(String dataId, String requestId, String ts) {
        StringBuilder text = new StringBuilder();
        if (dataId != null && !dataId.isBlank()) {
            text.append("id:").append(dataId).append(';');
        }
        if (requestId != null && !requestId.isBlank()) {
            text.append("request-id:").append(requestId).append(';');
        }
        return text.append("ts:").append(ts).append(';').toString();
    }

    private String sign(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no disponible", e);
        }
    }

    private static String part(String header, String key) {
        if (header == null) {
            return null;
        }
        for (String piece : header.split(",")) {
            String[] pair = piece.split("=", 2);
            if (pair.length == 2 && pair[0].trim().equals(key) && !pair[1].isBlank()) {
                return pair[1].trim();
            }
        }
        return null;
    }
}
