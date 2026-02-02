package com.afico.infrastructure.application.service;

import com.afico.infrastructure.application.dto.response.ProcessPaymentResponse;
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
 * 4. Después de éxito: Guardamos la transacción en BD
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentIdempotencyService {

    private final IdempotentPaymentRepository repository;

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
     * 
     * @param idempotencyKey UUID del cliente
     * @param loanId ID del préstamo
     * @param amount Monto pagado
     * @param mercadoPagoPaymentId ID del pago en Mercado Pago
     * @param status Estado: APPROVED, REJECTED, PENDING
     * @param response Respuesta a devolver
     */
    @Transactional
    public void recordPayment(
            String idempotencyKey,
            Long loanId,
            BigDecimal amount,
            String mercadoPagoPaymentId,
            String status,
            ProcessPaymentResponse response) {

        try {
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
                    .cardTokenEncrypted(null)
                    .build();

            repository.save(payment);

            log.info("✅ Payment recorded for idempotency - Key: {}, Loan: {}, Status: {}",
                    idempotencyKey, loanId, paymentStatus);

        } catch (Exception e) {
            log.error("⚠️ Error recording idempotent payment: {}", e.getMessage(), e);
            // No lanzar excepción: el pago ya se procesó
            // Solo falló el registro para caché
        }
    }

    /**
     * Encripta un token de tarjeta (para almacenar de forma segura)
     * TODO: Phase 2 - Implementar con AES encryption
     * 
     * @param token Token a encriptar
     * @return Token encriptado
     */
    public String encryptToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        // TODO: Use AES encryption
        return token;
    }

    /**
     * Desencripta un token de tarjeta
     * TODO: Phase 2 - Implementar con AES encryption
     * 
     * @param encryptedToken Token encriptado
     * @return Token desencriptado
     */
    public String decryptToken(String encryptedToken) {
        if (encryptedToken == null || encryptedToken.isBlank()) {
            return null;
        }
        // TODO: Use AES encryption
        return encryptedToken;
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
