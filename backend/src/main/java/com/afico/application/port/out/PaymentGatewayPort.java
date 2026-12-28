package com.afico.application.port.out;

import com.afico.application.dto.GatewayPayment;

import java.math.BigDecimal;
import java.util.Optional;

/** Puerto de salida hacia la pasarela de pagos. */
public interface PaymentGatewayPort {

    boolean isConfigured();

    Checkout createCheckout(CheckoutRequest request);

    /** @param idempotencyKey la pasarela garantiza un solo cargo por clave */
    GatewayPayment charge(CardCharge charge, String idempotencyKey);

    /** @return vacío si el pago no corresponde a un préstamo de este sistema */
    Optional<GatewayPayment> findPayment(String paymentId);

    record CheckoutRequest(Long loanId, BigDecimal amount, String description, String payerEmail, String payerName) {
    }

    record Checkout(String id, String url, String sandboxUrl) {
    }

    record CardCharge(Long loanId, BigDecimal amount, String cardToken, String paymentMethodId,
                      int installments, String payerEmail, String payerName) {
    }
}
