package com.afico.infrastructure.service;

import com.afico.application.dto.GatewayPayment;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.out.PaymentGatewayPort;
import com.afico.application.port.out.PaymentGatewayPort.CardCharge;
import com.afico.application.port.out.PaymentGatewayPort.Checkout;
import com.afico.application.port.out.PaymentGatewayPort.CheckoutRequest;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.application.usecase.LoanAccounts;
import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.PaymentGatewayException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Loan;
import com.afico.infrastructure.adapter.in.web.dto.response.ProcessPaymentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Pagos en línea: crea el checkout, cobra con tarjeta y concilia las notificaciones.
 * Las reglas sobre el préstamo viven en {@link ProcessPaymentUseCase}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MercadoPagoService {

    private final PaymentGatewayPort gateway;
    private final ProcessPaymentUseCase processPayment;
    private final PaymentIdempotencyService idempotency;
    private final SaveLoanPort loans;
    private final LoanAccounts accounts;

    public Checkout createCheckout(CheckoutRequest request) {
        requirePayable(request.loanId(), request.amount());
        // Mientras no se sepa si el cargo anterior se cobró, no se ofrece otra forma de pagar lo mismo
        if (idempotency.hasOpenCharge(request.loanId())) {
            throw new ConflictException("Hay un cobro con tarjeta de este préstamo sin confirmar. "
                    + "Revise el historial antes de volver a cobrar.");
        }
        return gateway.createCheckout(request);
    }

    /**
     * Cobra una tarjeta tokenizada. La clave se reserva antes de cobrar y viaja también a Mercado Pago,
     * de modo que un doble clic o un reintento nunca genera dos cargos. Mientras un cobro del préstamo
     * siga sin confirmar no se abre otro, aunque lo pida otra persona con otra clave.
     */
    public ProcessPaymentResponse chargeCard(CardCharge charge, String idempotencyKey) {
        // Antes de validar el préstamo: si este cobro ya terminó (quizá lo liquidó) se responde lo mismo que entonces
        Optional<ProcessPaymentResponse> finished =
                idempotency.finished(idempotencyKey, charge.loanId(), charge.amount());
        if (finished.isPresent()) {
            return finished.get();
        }
        requirePayable(charge.loanId(), charge.amount());
        Optional<ProcessPaymentResponse> previous =
                idempotency.reserve(idempotencyKey, charge.loanId(), charge.amount());
        if (previous.isPresent()) {
            return previous.get();
        }

        GatewayPayment payment;
        try {
            // Otra vez, ya con la reserva: otro cobro pudo terminar desde la primera revisión
            requirePayable(charge.loanId(), charge.amount());
            payment = gateway.charge(charge, idempotencyKey);
        } catch (BusinessRuleException e) {
            // No salió ningún cargo: la reserva no debe quedar bloqueando el préstamo
            idempotency.fail(idempotencyKey, e.getMessage());
            throw e;
        } catch (PaymentGatewayException e) {
            if (e.isOutcomeKnown()) {
                idempotency.fail(idempotencyKey, "El pago no pudo procesarse. Verifique los datos de la tarjeta.");
            }
            throw e;
        }

        ProcessPaymentResponse response = toResponse(payment);
        idempotency.complete(idempotencyKey, payment.id(), response);
        try {
            processPayment.syncGatewayPayment(payment);
        } catch (RuntimeException e) {
            // La tarjeta ya se cobró: no se informa un error al cliente; el webhook vuelve a intentar el registro
            log.error("Cargo {} aprobado en la pasarela pero no aplicado al préstamo {}; lo reintentará el webhook",
                    payment.id(), charge.loanId(), e);
        }
        return response;
    }

    /** Consulta el pago en Mercado Pago (la notificación solo trae el id) y actualiza el préstamo. */
    public void syncPayment(String paymentId) {
        gateway.findPayment(paymentId).ifPresentOrElse(payment -> {
            try {
                processPayment.syncGatewayPayment(payment);
                if (payment.idempotencyKey() != null) {
                    idempotency.linkGatewayPayment(payment.idempotencyKey(), payment.loanId(), payment.id());
                }
            } catch (ResourceNotFoundException e) {
                // Reintentar no lo arregla: el préstamo no existe. Queda en el log para conciliar.
                log.error("Pago {} de Mercado Pago apunta a un préstamo inexistente ({})", payment.id(), payment.loanId());
            }
        }, () -> log.warn("Pago {} de Mercado Pago sin referencia a un préstamo; se ignora", paymentId));
    }

    private void requirePayable(Long loanId, BigDecimal amount) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
        if (!loan.acceptsPayments()) {
            throw new BusinessRuleException("El préstamo no admite pagos (estado " + loan.getStatus() + ")");
        }
        // Por encima del saldo solo puede haber interés moratorio
        if (amount.compareTo(loan.getOutstandingBalance()) > 0) {
            BigDecimal due = accounts.totalDue(loanId);
            if (amount.compareTo(due) > 0) {
                throw new BusinessRuleException("El monto excede el saldo pendiente de $" + due);
            }
        }
    }

    private static ProcessPaymentResponse toResponse(GatewayPayment payment) {
        String status = payment.status().name();
        return switch (payment.status()) {
            case APPROVED -> new ProcessPaymentResponse(true, "Pago procesado exitosamente", payment.id(), status, null);
            case PENDING -> new ProcessPaymentResponse(true, "Pago en proceso. Se confirmará en cuanto se acredite",
                    payment.id(), status, null);
            case REJECTED, REFUNDED -> new ProcessPaymentResponse(false, "El pago fue rechazado", payment.id(), status,
                    payment.statusDetail());
        };
    }
}
