package com.afico.infrastructure.application.service;

import com.afico.infrastructure.application.dto.response.ProcessPaymentResponse;
import com.afico.infrastructure.config.EncryptionConfig;
import com.afico.infrastructure.persistence.entity.IdempotentPayment;
import com.afico.infrastructure.persistence.repository.IdempotentPaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Servicio de idempotencia para pagos
 * 
 * PROPÓSITO:
 * Prevenir pagos duplicados cuando el cliente reintenta por:
 * - Timeout de red
 * - Click doble accidental
 * - Navegador recargado
 * 
 * CÓMO FUNCIONA:
 * 1. Cliente genera UUID único (idempotencyKey) para cada intento de pago
 * 2. En el primer request: Procesamos y guardamos el resultado
 * 3. En reintentos con la MISMA key: Devolvemos el resultado anterior (sin procesar 2 veces)
 * 4. Después de éxito: Guardamos la transacción en BD (token encriptado)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentIdempotencyService {

    private final IdempotentPaymentRepository repository;
    private final EncryptionConfig.AES256GCMEncryptor textEncryptor;

    /**
     * Busca si un pago ya fue procesado
     * 
     * @param idempotencyKey UUID del cliente
     * @return Respuesta en caché si existe, null si es nuevo
     */
    @Transactional(readOnly = true)
    public ProcessPaymentResponse getPaymentByIdempotencyKey(String idempotencyKey) {
        Optional<IdempotentPayment> existing = repository.findByIdempotencyKey(idempotencyKey);

        if (existing.isPresent()) {
            IdempotentPayment payment = existing.get();

            log.info("🔄 Idempotent payment found - Status: {}, PaymentID: {}, CreatedAt: {}",
                    payment.getStatus(), payment.getMercadoPagoPaymentId(), payment.getCreatedAt());

            // Reconstruir respuesta del caché
            ProcessPaymentResponse response = new ProcessPaymentResponse(
                    isSuccessStatus(payment.getStatus()),
                    payment.getResponseMessage(),
                    payment.getMercadoPagoPaymentId(),
                    payment.getStatus().toString(),
                    null
            );

            return response;
        }

        return null; // Pago nuevo, no existe en caché
    }

    /**
     * Registra un pago procesado para futuros reintentos
     * El token de la tarjeta se encripta antes de guardar
     * 
     * @param idempotencyKey UUID del cliente
     * @param loanId ID del préstamo
     * @param amount Monto pagado
     * @param mercadoPagoPaymentId ID del pago en Mercado Pago
     * @param status Estado: APPROVED, REJECTED, PENDING
     * @param response Respuesta a devolver
     * @param cardToken Token de la tarjeta (será encriptado)
     */
    @Transactional
    public void recordPayment(
            String idempotencyKey,
            Long loanId,
            BigDecimal amount,
            String mercadoPagoPaymentId,
            String status,
            ProcessPaymentResponse response,
            String cardToken) {

        try {
            // Encriptar token si existe
            String encryptedToken = encryptToken(cardToken);

            // Convertir status de string a enum
            IdempotentPayment.PaymentStatus paymentStatus = mapStatus(status);

            // Crear registro
            IdempotentPayment payment = IdempotentPayment.builder()
                    .idempotencyKey(idempotencyKey)
                    .loanId(loanId)
                    .amount(amount)
                    .mercadoPagoPaymentId(mercadoPagoPaymentId)
                    .status(paymentStatus)
                    .responseMessage(response.getMessage())
                    .cardTokenEncrypted(encryptedToken)
                    .build();

            repository.save(payment);

            log.info("✅ Payment recorded for idempotency - Key: {}, Loan: {}, Status: {}, Token: {}",
                    idempotencyKey, loanId, paymentStatus,
                    encryptedToken != null ? "ENCRYPTED" : "NULL");

        } catch (Exception e) {
            log.error("⚠️ Error recording idempotent payment: {}", e.getMessage(), e);
            // No lanzar excepción: el pago ya se procesó
            // Solo falló el registro para caché
        }
    }

    /**
     * Versión sobrecargada sin token (para pagos sin guardar token)
     */
    @Transactional
    public void recordPayment(
            String idempotencyKey,
            Long loanId,
            BigDecimal amount,
            String mercadoPagoPaymentId,
            String status,
            ProcessPaymentResponse response) {

        recordPayment(idempotencyKey, loanId, amount, mercadoPagoPaymentId, status, response, null);
    }

    /**
     * Encripta un token de tarjeta usando AES-256-GCM
     * 
     * @param token Token a encriptar
     * @return Token encriptado (Base64)
     */
    public String encryptToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            String encrypted = textEncryptor.encrypt(token);
            log.debug("✅ Token encrypted successfully");
            return encrypted;
        } catch (Exception e) {
            log.error("❌ Error encrypting token: {}", e.getMessage());
            throw new RuntimeException("Token encryption failed", e);
        }
    }

    /**
     * Desencripta un token de tarjeta previamente encriptado
     * 
     * @param encryptedToken Token encriptado (Base64)
     * @return Token original
     */
    public String decryptToken(String encryptedToken) {
        if (encryptedToken == null || encryptedToken.isBlank()) {
            return null;
        }
        try {
            String decrypted = textEncryptor.decrypt(encryptedToken);
            log.debug("✅ Token decrypted successfully");
            return decrypted;
        } catch (Exception e) {
            log.error("❌ Error decrypting token: {}", e.getMessage());
            throw new RuntimeException("Token decryption failed", e);
        }
    }

    /**
     * Determina si un estado es exitoso
     */
    private boolean isSuccessStatus(IdempotentPayment.PaymentStatus status) {
        return status == IdempotentPayment.PaymentStatus.APPROVED
                || status == IdempotentPayment.PaymentStatus.PENDING;
    }

    /**
     * Convierte string de status a enum
     */
    private IdempotentPayment.PaymentStatus mapStatus(String status) {
        if (status == null) {
            return IdempotentPayment.PaymentStatus.PENDING;
        }

        try {
            return IdempotentPayment.PaymentStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown payment status: {}", status);
            return IdempotentPayment.PaymentStatus.PENDING;
        }
    }
}
