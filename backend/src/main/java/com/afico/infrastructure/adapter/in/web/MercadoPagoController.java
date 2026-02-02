package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.application.dto.request.MercadoPagoPreferenceRequest;
import com.afico.infrastructure.application.dto.request.ProcessPaymentRequest;
import com.afico.infrastructure.application.dto.response.MercadoPagoPreferenceResponse;
import com.afico.infrastructure.application.dto.response.MessageResponse;
import com.afico.infrastructure.application.dto.response.ProcessPaymentResponse;
import com.afico.infrastructure.application.service.MercadoPagoService;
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
 * - Procesamiento de webhooks (IPN)
 * - Obtención de public key
 */
@RestController
@RequestMapping("/api/v1/payments/mercadopago")
@RequiredArgsConstructor
@Slf4j
public class MercadoPagoController {

    private final MercadoPagoService mercadoPagoService;

    /**
     * Crea una preferencia de pago en Mercado Pago
     * POST /api/v1/payments/mercadopago/create-preference
     */
    @PostMapping("/create-preference")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECRETARIA', 'CLIENTE')")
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
     * El cliente envía:
     * - cardToken: Token generado por Checkout API (frontend)
     * - cardholderName: Nombre del titular
     * - cardholderEmail: Email del titular
     * - loanId: ID del préstamo
     * - amount: Monto a pagar
     */
    @PostMapping("/process-payment")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECRETARIA', 'CLIENTE')")
    public ResponseEntity<ProcessPaymentResponse> processPaymentWithToken(
            @Valid @RequestBody ProcessPaymentRequest request) {
        try {
            log.info("Processing payment with token for loan: {}, amount: {}, cardholder: {}",
                    request.getLoanId(), request.getAmount(), request.getCardholderName());

            // Procesar pago con token
            Payment payment = mercadoPagoService.processPaymentWithToken(
                    request.getLoanId(),
                    request.getAmount(),
                    request.getCardToken(),
                    request.getCardholderName(),
                    request.getCardholderEmail(),
                    request.getInstallments() != null ? request.getInstallments() : 1
            );

            // Preparar respuesta según el estado del pago
            ProcessPaymentResponse response;
            if ("approved".equals(payment.getStatus())) {
                response = new ProcessPaymentResponse(
                        true,
                        "Pago procesado exitosamente",
                        payment.getId().toString(),
                        payment.getStatus(),
                        null
                );
                log.info("✅ Payment approved: ID={}, Loan={}, Amount=${}", 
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

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error processing payment with token for loan {}: {}", 
                    request.getLoanId(), e.getMessage(), e);
            
            String errorMessage = "Error al procesar el pago: ";
            if (e.getMessage().contains("Invalid card")) {
                errorMessage = "Tarjeta inválida o expirada";
            } else if (e.getMessage().contains("insufficient_funds")) {
                errorMessage = "Fondos insuficientes";
            } else if (e.getMessage().contains("invalid_amount")) {
                errorMessage = "Monto inválido";
            } else {
                errorMessage += e.getMessage();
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
     * Mercado Pago envía notificaciones cuando cambia el estado de un pago
     * Formato: ?topic=payment&id=123456789
     */
    @PostMapping("/webhook")
    public ResponseEntity<MessageResponse> handleWebhook(
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String id,
            @RequestBody(required = false) Map<String, Object> payload) {
        try {
            log.info("Mercado Pago webhook received - Topic: {}, ID: {}", topic, id);

            if (topic != null && id != null) {
                // Mercado Pago envía topic + id en query params
                mercadoPagoService.processWebhookNotification(topic, id);
            } else if (payload != null) {
                // Algunas versiones envían data en el body
                String type = (String) payload.get("type");
                Object dataId = payload.get("data");
                if (dataId instanceof Map) {
                    String dataIdStr = String.valueOf(((Map<?, ?>) dataId).get("id"));
                    mercadoPagoService.processWebhookNotification(type, dataIdStr);
                }
            }

            return ResponseEntity.ok(new MessageResponse(true, "Webhook procesado"));

        } catch (Exception e) {
            log.error("Error processing Mercado Pago webhook: {}", e.getMessage(), e);
            // Retornar 200 para que Mercado Pago no reintente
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
