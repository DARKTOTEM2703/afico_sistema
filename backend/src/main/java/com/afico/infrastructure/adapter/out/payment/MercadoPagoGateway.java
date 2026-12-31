package com.afico.infrastructure.adapter.out.payment;

import com.afico.application.dto.GatewayPayment;
import com.afico.application.port.out.PaymentGatewayPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.PaymentGatewayException;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.payment.PaymentCreateRequest;
import com.mercadopago.client.payment.PaymentPayerRequest;
import com.mercadopago.client.preference.PreferenceBackUrlsRequest;
import com.mercadopago.client.preference.PreferenceClient;
import com.mercadopago.client.preference.PreferenceItemRequest;
import com.mercadopago.client.preference.PreferencePayerRequest;
import com.mercadopago.client.preference.PreferenceRequest;
import com.mercadopago.core.MPRequestOptions;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.afico.domain.model.FinancialMode;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Único punto que conoce el SDK de Mercado Pago. */
@Slf4j
@Component
public class MercadoPagoGateway implements PaymentGatewayPort {

    private static final String REFERENCE_PREFIX = "LOAN-";
    private static final String STATEMENT_DESCRIPTOR = "AFICO";
    private static final String KEY_METADATA = "idempotency_key";

    private final String accessToken;
    private final String frontendUrl;
    private final String notificationUrl;

    public MercadoPagoGateway(@Value("${mercadopago.access-token:}") String accessToken,
                              @Value("${app.frontend.url}") String frontendUrl,
                              @Value("${app.backend.url}") String backendUrl,
                              @Value("${server.servlet.context-path:}") String contextPath) {
        this.accessToken = accessToken;
        this.frontendUrl = frontendUrl;
        this.notificationUrl = backendUrl + contextPath + "/api/v1/payments/mercadopago/webhook";
        if (accessToken != null && !accessToken.isBlank() && !FinancialMode.isTestCredential(accessToken)) {
            // Nunca se escribe la credencial
            log.error("Credencial de Mercado Pago rechazada: en modo simulación solo se aceptan las de prueba (TEST-). "
                    + "Los pagos en línea quedan bloqueados.");
        }
    }

    @Override
    public boolean isConfigured() {
        return FinancialMode.isTestCredential(accessToken);
    }

    @Override
    public Checkout createCheckout(CheckoutRequest request) {
        PreferenceRequest preference = PreferenceRequest.builder()
                .items(List.of(PreferenceItemRequest.builder()
                        .id("loan-" + request.loanId())
                        .title(request.description())
                        .quantity(1)
                        .currencyId("MXN")
                        .unitPrice(request.amount())
                        .build()))
                .payer(PreferencePayerRequest.builder().email(request.payerEmail()).name(request.payerName()).build())
                .backUrls(PreferenceBackUrlsRequest.builder()
                        .success(frontendUrl + "/portal/pago?resultado=aprobado")
                        .failure(frontendUrl + "/portal/pago?resultado=rechazado")
                        .pending(frontendUrl + "/portal/pago?resultado=pendiente")
                        .build())
                .notificationUrl(notificationUrl)
                .autoReturn("approved")
                .externalReference(REFERENCE_PREFIX + request.loanId())
                .statementDescriptor(STATEMENT_DESCRIPTOR)
                .build();
        Preference created = call(() -> new PreferenceClient().create(preference, options(null)));
        // En simulación el enlace que se comparte es siempre el de pruebas
        String url = created.getSandboxInitPoint() != null ? created.getSandboxInitPoint() : created.getInitPoint();
        return new Checkout(created.getId(), url, created.getSandboxInitPoint());
    }

    @Override
    public GatewayPayment charge(CardCharge charge, String idempotencyKey) {
        String name = charge.payerName().trim();
        int space = name.indexOf(' ');
        PaymentCreateRequest request = PaymentCreateRequest.builder()
                .token(charge.cardToken())
                .transactionAmount(charge.amount())
                .paymentMethodId(charge.paymentMethodId())
                .installments(charge.installments())
                .payer(PaymentPayerRequest.builder()
                        .email(charge.payerEmail())
                        .firstName(space < 0 ? name : name.substring(0, space))
                        .lastName(space < 0 ? name : name.substring(space + 1))
                        .build())
                .description("Pago de préstamo " + charge.loanId())
                .externalReference(REFERENCE_PREFIX + charge.loanId())
                .metadata(Map.of(KEY_METADATA, idempotencyKey))
                .notificationUrl(notificationUrl)
                .statementDescriptor(STATEMENT_DESCRIPTOR)
                .build();
        Payment payment = call(() -> new PaymentClient().create(request, options(idempotencyKey)));
        return toGatewayPayment(payment, charge.loanId());
    }

    @Override
    public Optional<GatewayPayment> findPayment(String paymentId) {
        long id = Long.parseLong(paymentId);
        Payment payment = call(() -> new PaymentClient().get(id, options(null)));
        return loanIdFrom(payment.getExternalReference()).map(loanId -> toGatewayPayment(payment, loanId));
    }

    /** Un 408 o un 409 no aseguran que no hubo cargo: se tratan como resultado desconocido. */
    static boolean isDefinitive(int httpStatus) {
        return httpStatus >= 400 && httpStatus < 500 && httpStatus != 408 && httpStatus != 409;
    }

    static Optional<Long> loanIdFrom(String externalReference) {
        if (externalReference == null || !externalReference.matches(REFERENCE_PREFIX + "\\d{1,18}")) {
            return Optional.empty();
        }
        return Optional.of(Long.parseLong(externalReference.substring(REFERENCE_PREFIX.length())));
    }

    static GatewayPayment.Status statusFrom(String status) {
        return switch (status == null ? "" : status) {
            case "approved" -> GatewayPayment.Status.APPROVED;
            case "rejected", "cancelled" -> GatewayPayment.Status.REJECTED;
            case "refunded", "charged_back" -> GatewayPayment.Status.REFUNDED;
            // pending, in_process, authorized, in_mediation y cualquier estado nuevo: aún no hay dinero firme
            default -> GatewayPayment.Status.PENDING;
        };
    }

    private static GatewayPayment toGatewayPayment(Payment payment, Long loanId) {
        Object key = payment.getMetadata() == null ? null : payment.getMetadata().get(KEY_METADATA);
        return new GatewayPayment(String.valueOf(payment.getId()), loanId, statusFrom(payment.getStatus()),
                payment.getStatusDetail(), payment.getTransactionAmount(), payment.getTransactionAmountRefunded(),
                key == null ? null : key.toString(),
                payment.getDateApproved() == null ? null
                        : payment.getDateApproved().atZoneSameInstant(ZoneId.systemDefault()).toLocalDate());
    }

    private static String maskEmails(String text) {
        return text == null ? null : text.replaceAll("[\\w.+%-]+@[\\w.-]+", "[correo]");
    }

    private MPRequestOptions options(String idempotencyKey) {
        var builder = MPRequestOptions.builder().accessToken(accessToken);
        if (idempotencyKey != null) {
            builder.customHeaders(Map.of("X-Idempotency-Key", idempotencyKey));
        }
        return builder.build();
    }

    private <T> T call(GatewayCall<T> request) {
        if (!isConfigured()) {
            throw new BusinessRuleException(accessToken == null || accessToken.isBlank()
                    ? "Los pagos en línea no están configurados"
                    : "Pagos en línea bloqueados: el sistema está en simulación y la credencial no es de prueba");
        }
        try {
            return request.execute();
        } catch (MPApiException e) {
            int status = e.getStatusCode();
            // El cuerpo del error puede traer datos del pagador: los correos se ocultan antes de anotarlo
            log.error("Mercado Pago respondió {}: {}", status, maskEmails(
                    e.getApiResponse() != null ? e.getApiResponse().getContent() : e.getMessage()));
            throw new PaymentGatewayException("Mercado Pago rechazó la solicitud", isDefinitive(status), e);
        } catch (MPException e) {
            log.error("Sin respuesta de Mercado Pago", e);
            throw new PaymentGatewayException("No hubo respuesta de Mercado Pago", false, e);
        }
    }

    @FunctionalInterface
    private interface GatewayCall<T> {
        T execute() throws MPException, MPApiException;
    }
}
