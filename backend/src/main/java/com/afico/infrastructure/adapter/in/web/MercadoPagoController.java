package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.model.FinancialMode;
import com.afico.application.port.out.PaymentGatewayPort.CardCharge;
import com.afico.application.port.out.PaymentGatewayPort.Checkout;
import com.afico.application.port.out.PaymentGatewayPort.CheckoutRequest;
import com.afico.infrastructure.adapter.in.web.dto.request.MercadoPagoPreferenceRequest;
import com.afico.infrastructure.adapter.in.web.dto.request.OnlinePaymentRequest;
import com.afico.infrastructure.adapter.in.web.dto.response.MercadoPagoPreferenceResponse;
import com.afico.infrastructure.adapter.in.web.dto.response.MessageResponse;
import com.afico.infrastructure.adapter.in.web.dto.response.ProcessPaymentResponse;
import com.afico.infrastructure.service.MercadoPagoService;
import com.afico.infrastructure.adapter.out.payment.WebhookSignatureValidator;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Pagos en línea. Los datos de la tarjeta nunca llegan aquí: el navegador los cambia por un token.
 * Los errores los traduce {@link GlobalExceptionHandler}.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/payments/mercadopago")
@RequiredArgsConstructor
@Tag(name = "Mercado Pago", description = "Checkout, cobro con tarjeta y notificaciones")
public class MercadoPagoController {

    private final MercadoPagoService mercadoPago;
    private final WebhookSignatureValidator signature;

    @Value("${mercadopago.public-key:}")
    private String publicKey;

    @PostMapping("/create-preference")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    @Operation(summary = "Crear un enlace de pago")
    public MercadoPagoPreferenceResponse createPreference(@Valid @RequestBody MercadoPagoPreferenceRequest request) {
        Checkout checkout = mercadoPago.createCheckout(new CheckoutRequest(request.getLoanId(), request.getAmount(),
                request.getDescription(), request.getPayerEmail(), request.getPayerName()));
        return new MercadoPagoPreferenceResponse(true, "Enlace de pago creado", checkout.id(), checkout.url(),
                checkout.sandboxUrl());
    }

    @PostMapping("/process-payment")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    @Operation(summary = "Cobrar una tarjeta tokenizada", description = "Repetir la misma idempotencyKey no vuelve a cobrar")
    public ProcessPaymentResponse processPayment(@Valid @RequestBody OnlinePaymentRequest request) {
        return mercadoPago.chargeCard(new CardCharge(request.getLoanId(), request.getAmount(), request.getCardToken(),
                request.getPaymentMethodId(), request.getInstallments() == null ? 1 : request.getInstallments(),
                request.getCardholderEmail(), request.getCardholderName()), request.getIdempotencyKey());
    }

    /**
     * Notificación de Mercado Pago. Solo se procesa si la firma es válida, y se usa el id que viene en la URL
     * porque es el que está firmado. Si algo falla se responde con error para que Mercado Pago reintente.
     */
    @PostMapping("/webhook")
    @Operation(summary = "Recibir notificaciones de Mercado Pago")
    public ResponseEntity<MessageResponse> webhook(
            @RequestHeader(value = "x-signature", required = false) String signatureHeader,
            @RequestHeader(value = "x-request-id", required = false) String requestId,
            @RequestParam(value = "data.id", required = false) String dataId,
            @RequestParam(value = "type", required = false) String type,
            @RequestBody(required = false) JsonNode body) {
        if (!signature.isValid(signatureHeader, requestId, dataId)) {
            log.warn("Notificación de Mercado Pago rechazada: firma inválida");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new MessageResponse(false, "Firma inválida"));
        }
        String topic = type != null ? type : body == null ? null : body.path("type").asText(null);
        if (!"payment".equals(topic) || dataId == null || !dataId.matches("\\d{1,18}")) {
            return ResponseEntity.ok(new MessageResponse(true, "Notificación ignorada"));
        }
        mercadoPago.syncPayment(dataId);
        return ResponseEntity.ok(new MessageResponse(true, "Notificación procesada"));
    }

    @GetMapping("/public-key")
    @Operation(summary = "Clave pública para tokenizar tarjetas en el navegador")
    public Map<String, Object> publicKey() {
        // Una clave que no sea de prueba no sale del servidor: con ella el navegador tokenizaría tarjetas reales
        boolean test = FinancialMode.isTestCredential(publicKey);
        return Map.of("configured", test, "publicKey", test ? publicKey : "");
    }
}
