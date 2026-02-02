package com.afico.infrastructure.application.service;

import com.mercadopago.MercadoPagoConfig;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.payment.PaymentCreateRequest;
import com.mercadopago.client.preference.*;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio para integración con Mercado Pago
 * - Creación de preferencias de pago
 * - Procesamiento de webhooks/IPN
 * - Validación de pagos
 * - Integración con BD y Email (próximos pasos)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MercadoPagoService {

    @Value("${mercadopago.access-token}")
    private String accessToken;

    @Value("${mercadopago.public-key}")
    private String publicKey;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    @Value("${app.backend.url:http://localhost:8888}")
    private String backendUrl;

    /**
     * Crea una preferencia de pago en Mercado Pago
     * 
     * @param loanId ID del préstamo
     * @param amount Monto a pagar
     * @param description Descripción del pago
     * @param payerEmail Email del pagador
     * @param payerName Nombre del pagador
     * @return Preferencia creada con init_point para redirección
     */
    public Preference createPaymentPreference(
            Long loanId,
            BigDecimal amount,
            String description,
            String payerEmail,
            String payerName) throws MPException, MPApiException {

        // Configurar Mercado Pago con el access token
        MercadoPagoConfig.setAccessToken(accessToken);

        // Crear item de pago
        PreferenceItemRequest item = PreferenceItemRequest.builder()
                .id("loan-" + loanId)
                .title(description)
                .description("Pago de préstamo #" + loanId)
                .quantity(1)
                .currencyId("MXN")
                .unitPrice(amount)
                .build();

        List<PreferenceItemRequest> items = new ArrayList<>();
        items.add(item);

        // Configurar pagador
        PreferencePayerRequest payer = PreferencePayerRequest.builder()
                .email(payerEmail)
                .name(payerName)
                .build();

        // URLs de retorno
        PreferenceBackUrlsRequest backUrls = PreferenceBackUrlsRequest.builder()
                .success(frontendUrl + "/payments/success?loanId=" + loanId)
                .failure(frontendUrl + "/payments/failure?loanId=" + loanId)
                .pending(frontendUrl + "/payments/pending?loanId=" + loanId)
                .build();

        // URL de notificación (webhook)
        String notificationUrl = backendUrl + "/afico-core/api/v1/payments/mercadopago/webhook";

        // Crear preferencia
        PreferenceRequest preferenceRequest = PreferenceRequest.builder()
                .items(items)
                .payer(payer)
                .backUrls(backUrls)
                .notificationUrl(notificationUrl)
                .autoReturn("approved") // Auto-return cuando se aprueba
                .externalReference("LOAN-" + loanId) // Referencia externa para identificar el pago
                .statementDescriptor("AFICO - Préstamo #" + loanId) // Aparece en el estado de cuenta
                .build();

        // Cliente para crear preferencia
        PreferenceClient client = new PreferenceClient();
        Preference preference = client.create(preferenceRequest);

        log.info("Mercado Pago preference created: {} for loan: {}", preference.getId(), loanId);

        return preference;
    }

    /**
     * Procesa una notificación IPN de Mercado Pago
     * 
     * @param type Tipo de notificación (payment, merchant_order, etc.)
     * @param dataId ID del recurso notificado
     */
    public void processWebhookNotification(String type, String dataId) {
        try {
            log.info("Processing Mercado Pago webhook: type={}, dataId={}", type, dataId);

            // Configurar access token
            MercadoPagoConfig.setAccessToken(accessToken);

            if ("payment".equals(type)) {
                processPaymentNotification(Long.parseLong(dataId));
            } else if ("merchant_order".equals(type)) {
                processMerchantOrderNotification(Long.parseLong(dataId));
            } else {
                log.warn("Unknown notification type: {}", type);
            }

        } catch (Exception e) {
            log.error("Error processing Mercado Pago webhook: {}", e.getMessage(), e);
        }
    }

    /**
     * Procesa una notificación de pago
     */
    private void processPaymentNotification(Long paymentId) throws MPException, MPApiException {
        // Obtener información del pago
        com.mercadopago.client.payment.PaymentClient paymentClient = new com.mercadopago.client.payment.PaymentClient();
        com.mercadopago.resources.payment.Payment payment = paymentClient.get(paymentId);

        log.info("Payment notification - ID: {}, Status: {}, ExternalRef: {}",
                payment.getId(),
                payment.getStatus(),
                payment.getExternalReference());

        // Extraer ID del préstamo de la referencia externa
        String externalRef = payment.getExternalReference();
        if (externalRef != null && externalRef.startsWith("LOAN-")) {
            Long loanId = Long.parseLong(externalRef.substring(5));

            // Procesar según el estado del pago
            switch (payment.getStatus()) {
                case "approved":
                    processApprovedPayment(loanId, payment);
                    break;
                case "rejected":
                    processRejectedPayment(loanId, payment);
                    break;
                case "pending":
                    processPendingPayment(loanId, payment);
                    break;
                case "refunded":
                    processRefundedPayment(loanId, payment);
                    break;
                default:
                    log.warn("Unknown payment status: {}", payment.getStatus());
            }
        }
    }

    /**
     * Procesa un pago aprobado - Actualiza BD, genera email, marca cuota como pagada
     * TODO: Integrar con BD cuando se creen los ports
     */
    private void processApprovedPayment(Long loanId, com.mercadopago.resources.payment.Payment payment) {
        try {
            BigDecimal paidAmount = new BigDecimal(payment.getTransactionAmount().toString());

            log.info("✅ Payment approved for loan {}: ${} - Payment ID: {}",
                    loanId, paidAmount, payment.getId());

            // TODO: Actualizar el loan (saldo pendiente)
            // TODO: Marcar la cuota como pagada en el amortization schedule
            // TODO: Enviar email de confirmación

        } catch (Exception e) {
            log.error("Error processing approved payment for loan {}: {}", loanId, e.getMessage(), e);
        }
    }

    /**
     * Procesa un pago rechazado
     */
    private void processRejectedPayment(Long loanId, com.mercadopago.resources.payment.Payment payment) {
        log.warn("❌ Payment rejected for loan {}: Reason: {}",
                loanId, payment.getStatusDetail());

        // TODO: Notificar al cliente sobre el rechazo
        // TODO: Registrar intento fallido
    }

    /**
     * Procesa un pago pendiente
     */
    private void processPendingPayment(Long loanId, com.mercadopago.resources.payment.Payment payment) {
        log.info("⏳ Payment pending for loan {}: Status: {}",
                loanId, payment.getStatusDetail());

        // TODO: Marcar pago como pendiente
        // TODO: Notificar al cliente que está en proceso
    }

    /**
     * Procesa un reembolso
     */
    private void processRefundedPayment(Long loanId, com.mercadopago.resources.payment.Payment payment) {
        log.info("💰 Payment refunded for loan {}: Amount: ${}",
                loanId, payment.getTransactionAmount());

        // TODO: Revertir el pago en el sistema
        // TODO: Notificar al cliente sobre el reembolso
    }

    /**
     * Procesa una notificación de orden de comercio
     */
    private void processMerchantOrderNotification(Long orderId) throws MPException, MPApiException {
        // Implementar si se necesita procesar merchant orders
        log.info("Merchant order notification received: {}", orderId);
    }

    /**
     * Obtiene el public key para el frontend
     */
    public String getPublicKey() {
        return publicKey;
    }

    /**
     * Procesa un pago directo usando un token de tarjeta (Checkout API + API de Pagos)
     * El cliente envía un token de tarjeta generado desde el frontend
     * 
     * @param loanId ID del préstamo a pagar
     * @param amount Monto a pagar
     * @param cardToken Token de la tarjeta (generado por Checkout API)
     * @param cardholderName Nombre del titular de la tarjeta
     * @param cardholderEmail Email del titular
     * @param installments Número de cuotas (1 por defecto)
     * @return Payment procesado por Mercado Pago
     */
    public Payment processPaymentWithToken(
            Long loanId,
            BigDecimal amount,
            String cardToken,
            String cardholderName,
            String cardholderEmail,
            Integer installments) throws MPException, MPApiException {

        // Configurar acceso a Mercado Pago
        MercadoPagoConfig.setAccessToken(accessToken);

        try {
            // Crear solicitud de pago con token
            PaymentCreateRequest paymentRequest = PaymentCreateRequest.builder()
                    .token(cardToken)
                    .transactionAmount(amount)
                    .paymentMethodId("credit_card")
                    .installments(installments != null ? installments : 1)
                    .payer(
                        com.mercadopago.client.payment.PaymentPayerRequest.builder()
                            .email(cardholderEmail)
                            .firstName(cardholderName.split(" ")[0])
                            .lastName(cardholderName.contains(" ") 
                                ? cardholderName.substring(cardholderName.indexOf(" ") + 1) 
                                : cardholderName)
                            .build()
                    )
                    .description("Pago de cuota préstamo AFICO #" + loanId)
                    .externalReference("LOAN-" + loanId)
                    .statementDescriptor("AFICO - Cuota #" + loanId)
                    .build();

            // Procesar pago
            PaymentClient client = new PaymentClient();
            Payment payment = client.create(paymentRequest);

            log.info("✅ Payment processed: Status={}, PaymentID={}, Loan={}, Amount=${}",
                    payment.getStatus(), payment.getId(), loanId, amount);
            log.debug("Cardholder name (de-identified): {}", cardholderName != null ? cardholderName.substring(0, 1) + "***" : "N/A");

            // Procesar según el estado del pago
            if ("approved".equals(payment.getStatus())) {
                processApprovedPayment(loanId, payment);
            } else if ("pending".equals(payment.getStatus())) {
                processPendingPayment(loanId, payment);
            } else if ("rejected".equals(payment.getStatus())) {
                processRejectedPayment(loanId, payment);
            }

            return payment;

        } catch (MPException | MPApiException e) {
            log.error("❌ Error processing payment with token for loan {}: {}", loanId, e.getMessage(), e);
            throw e;
        }
    }
}
