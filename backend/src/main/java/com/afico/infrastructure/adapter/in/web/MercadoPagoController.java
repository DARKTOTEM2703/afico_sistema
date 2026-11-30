package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.application.dto.request.MercadoPagoPreferenceRequest;
import com.afico.infrastructure.application.dto.request.ProcessPaymentRequest;
import com.afico.infrastructure.application.dto.request.WebhookPaymentRequest;
import com.afico.infrastructure.application.dto.response.MercadoPagoPreferenceResponse;
import com.afico.infrastructure.application.dto.response.MessageResponse;
import com.afico.infrastructure.application.dto.response.ProcessPaymentResponse;
import com.afico.infrastructure.application.service.MercadoPagoService;
import com.afico.infrastructure.application.service.PaymentIdempotencyService;
import com.afico.infrastructure.application.service.WebhookSignatureValidator;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller para endpoints de Mercado Pago
 * - Creación de preferencias
 * - Procesamiento de pagos con token (Checkout API)
 * - Procesamiento de webhooks (IPN)
 * - Obtención de public key
 * 
 * SEGURIDAD:
 * - Idempotency keys: Previenen duplicados
 * - Webhook signature validation: Verifica que webhooks vienen de MP
 * - Token-based payments: Card nunca toca backend
 */
@RestController
@RequestMapping("/api/v1/payments/mercadopago")
@RequiredArgsConstructor
@Slf4j
public class MercadoPagoController {

    private final MercadoPagoService mercadoPagoService;
    private final PaymentIdempotencyService idempotencyService;
    private final WebhookSignatureValidator webhookValidator;

    /**
     * Crea una preferencia de pago en Mercado Pago
     * POST /api/v1/payments/mercadopago/create-preference
     */
    @PostMapping("/create-preference")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR', 'CLIENT')")
    public ResponseEntity<MercadoPagoPreferenceResponse> createPreference(
            @Valid @RequestBody MercadoPagoPreferenceRequest request) {
        try {
            log.info("Creating Mercado Pago preference for loan: {}, amount: {}",
                    request.getLoanId(), request.getAmount());

            Preference preference = mercadoPagoService.createPaymentPreference(
                    request.getLoanId(),
                    request.getAmount(),
                    request.getDescription(),
                    request.getPayerEmail(),
                    request.getPayerName()
            );

            MercadoPagoPreferenceResponse response = new MercadoPagoPreferenceResponse(
                    true,
                    "Preferencia creada exitosamente",
                    preference.getId(),
                    preference.getInitPoint(),
                    preference.getSandboxInitPoint()
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error creating Mercado Pago preference: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new MercadoPagoPreferenceResponse(
                            false,
                            "Error al crear preferencia: " + e.getMessage()
                    ));
        }
    }

    /**
     * Procesa un pago directamente con token de tarjeta (Checkout API + API de Pagos)
     * POST /api/v1/payments/mercadopago/process-payment
     * 
     * SEGURIDAD:
     * - idempotencyKey: UUID único que previene pagos duplicados
     *   El cliente genera esto y lo reutiliza en reintentos
     * - Validamos que no exista otro pago con la misma clave
     * - Si existe, devolvemos el resultado anterior (no procesamos 2 veces)
     * 
     * Request:
     * {
     *   "loanId": 123,
     *   "amount": 500.00,
     *   "description": "Pago de cuota #5",
     *   "cardToken": "token_abc123...",  // Del Checkout API
     *   "cardholderName": "Juan Pérez",
     *   "cardholderEmail": "juan@example.com",
     *   "idempotencyKey": "uuid-1234-5678-9012"  // ← CRÍTICO
     * }
     */
    @PostMapping("/process-payment")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR', 'CLIENT')")
    public ResponseEntity<ProcessPaymentResponse> processPaymentWithToken(
            @Valid @RequestBody ProcessPaymentRequest request) {
        try {
            // PASO 1: Verificar idempotency key (¿Ya procesamos este pago?)
            ProcessPaymentResponse cachedResponse = idempotencyService
                .getPaymentByIdempotencyKey(request.getIdempotencyKey());
            
            if (cachedResponse != null) {
                log.info("🔄 Idempotent request detected - Returning cached response for key: {}",
                        request.getIdempotencyKey());
                return ResponseEntity.ok(cachedResponse);
            }

            log.info("💳 Processing new payment - Idempotency key: {}, Loan: {}, Amount: ${}",
                    request.getIdempotencyKey(), request.getLoanId(), request.getAmount());

            // PASO 2: Procesar pago con token
            Payment payment = mercadoPagoService.processPaymentWithToken(
                    request.getLoanId(),
                    request.getAmount(),
                    request.getCardToken(),
                    request.getCardholderName(),
                    request.getCardholderEmail(),
                    request.getInstallments() != null ? request.getInstallments() : 1
            );

            // PASO 3: Preparar respuesta según el estado del pago
            ProcessPaymentResponse response;
            if ("approved".equals(payment.getStatus())) {
                response = new ProcessPaymentResponse(
                        true,
                        "Pago procesado exitosamente",
                        payment.getId().toString(),
                        payment.getStatus(),
                        null
                );
                log.info("✅ Payment approved: ID={}, Loan={}, Amount={}",
                        payment.getId(), request.getLoanId(), request.getAmount());
            } else if ("pending".equals(payment.getStatus())) {
                response = new ProcessPaymentResponse(
                        true,
                        "Pago en proceso. Te notificaremos cuando se complete",
                        payment.getId().toString(),
                        payment.getStatus(),
                        null
                );
                log.info("⏳ Payment pending: ID={}, Loan={}",
                        payment.getId(), request.getLoanId());
            } else {
                response = new ProcessPaymentResponse(
                        false,
                        "El pago fue rechazado: " + payment.getStatusDetail(),
                        payment.getId().toString(),
                        payment.getStatus(),
                        payment.getStatusDetail()
                );
                log.warn("❌ Payment rejected: ID={}, Loan={}, Reason={}",
                        payment.getId(), request.getLoanId(), payment.getStatusDetail());
            }

            // PASO 4: Guardar respuesta para idempotency (en caso de reintento)
            idempotencyService.recordPayment(
                request.getIdempotencyKey(),
                request.getLoanId(),
                request.getAmount(),
                payment.getId().toString(),
                payment.getStatus(),
                response
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("❌ Error processing payment - Idempotency key: {}, Loan: {}: {}",
                    request.getIdempotencyKey(), request.getLoanId(), e.getMessage(), e);

            String errorMessage = "Error al procesar el pago: ";
            if (e.getMessage() != null) {
                if (e.getMessage().contains("Invalid card")) {
                    errorMessage = "Tarjeta inválida o expirada";
                } else if (e.getMessage().contains("insufficient_funds")) {
                    errorMessage = "Fondos insuficientes";
                } else if (e.getMessage().contains("invalid_amount")) {
                    errorMessage = "Monto inválido";
                } else {
                    errorMessage += e.getMessage();
                }
            }

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ProcessPaymentResponse(
                            false,
                            errorMessage,
                            null,
                            "rejected",
                            e.getMessage()
                    ));
        }
    }

    /**
     * Webhook para recibir notificaciones IPN de Mercado Pago
     * POST /api/v1/payments/mercadopago/webhook
     * 
     * SEGURIDAD:
     * - Valida la firma X-Signature (asegura que viene de Mercado Pago)
     * - Verifica timestamp para antirreplay
     * - Procesa pagos solo si la firma es válida
     * 
     * Mercado Pago envía:
     * - Header: X-Signature: ts=TIMESTAMP,v1=HMAC_SHA256_SIGNATURE
     * - Query: topic=payment&id=123456789
     * - Body: JSON con datos del pago
     */
    @PostMapping("/webhook")
    public ResponseEntity<MessageResponse> handleWebhook(
            @RequestHeader(value = "X-Signature", required = false) String xSignature,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String id,
            @RequestBody(required = false) String bodyPayload) {
        try {
            log.info("🔔 Mercado Pago webhook received - Topic: {}, ID: {}", topic, id);

            // PASO 1: Validar firma del webhook
            if (!webhookValidator.validateWebhookSignature(xSignature, bodyPayload, requestId)) {
                log.error("🚨 Invalid webhook signature. Rejecting.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new MessageResponse(false, "Invalid signature"));
            }

            log.info("✅ Webhook signature validated. Processing payment notification.");

            // PASO 2: Procesar notificación
            if (topic != null && id != null) {
                mercadoPagoService.processWebhookNotification(topic, id);
            } else {
                log.warn("Missing topic or id in webhook");
            }

            return ResponseEntity.ok(new MessageResponse(true, "Webhook procesado"));

        } catch (Exception e) {
            log.error("⚠️ Error processing webhook: {}", e.getMessage(), e);
            // Retornar 200 para que Mercado Pago no reintente infinitamente
            return ResponseEntity.ok(new MessageResponse(false, "Error procesando webhook"));
        }
    }

    /**
     * Obtiene el public key de Mercado Pago para el frontend
     * GET /api/v1/payments/mercadopago/public-key
     */
    @GetMapping("/public-key")
    public ResponseEntity<Map<String, String>> getPublicKey() {
        try {
            String publicKey = mercadoPagoService.getPublicKey();
            return ResponseEntity.ok(Map.of(
                    "success", "true",
                    "publicKey", publicKey
            ));
        } catch (Exception e) {
            log.error("Error getting public key: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error obteniendo public key"));
        }
    }

    /**
     * Endpoint de prueba para verificar configuración
     * GET /api/v1/payments/mercadopago/test
     */
    @GetMapping("/test")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> testConfiguration() {
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "message", "Mercado Pago integration is configured",
                "publicKey", mercadoPagoService.getPublicKey().substring(0, 20) + "..."
        ));
    }
}
