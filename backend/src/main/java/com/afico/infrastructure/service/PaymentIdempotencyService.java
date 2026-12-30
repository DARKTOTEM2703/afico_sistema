package com.afico.infrastructure.service;

import com.afico.domain.exception.ConflictException;
import com.afico.infrastructure.adapter.in.web.dto.response.ProcessPaymentResponse;
import com.afico.infrastructure.adapter.out.persistence.entity.IdempotentPayment;
import com.afico.infrastructure.adapter.out.persistence.entity.IdempotentPayment.PaymentStatus;
import com.afico.infrastructure.adapter.out.persistence.repository.IdempotentPaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Evita cobrar dos veces. La clave se reserva con un INSERT único antes de llamar a la pasarela: si dos
 * solicitudes llegan a la vez, solo una obtiene la reserva. Además, cada préstamo admite un solo cobro
 * con tarjeta sin confirmar, aunque las claves sean distintas.
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.REQUIRES_NEW)
public class PaymentIdempotencyService {

    /** Pasado este tiempo, una reserva sin resultado se considera abandonada (p. ej. el servidor se reinició). */
    private static final Duration ABANDONED_AFTER = Duration.ofMinutes(2);

    private final IdempotentPaymentRepository repository;
    private final Clock clock;

    /** @return vacío si quien llama debe cobrar; la respuesta original si la operación ya terminó */
    public Optional<ProcessPaymentResponse> reserve(String key, Long loanId, BigDecimal amount) {
        LocalDateTime now = LocalDateTime.now(clock);
        repository.lockLoan(loanId);
        if (repository.insertIfAbsent(key, loanId, amount, now) == 1) {
            // Al lanzar se deshace la reserva recién creada
            if (repository.countOpenCharges(loanId, key) > 0) {
                throw new ConflictException("Hay otro cobro con tarjeta de este préstamo sin confirmar. "
                        + "Revise el historial antes de volver a cobrar.");
            }
            return Optional.empty();
        }
        Optional<ProcessPaymentResponse> finished = finished(key, loanId, amount);
        if (finished.isPresent()) {
            return finished;
        }
        // La misma clave viaja a la pasarela, así que retomar una reserva abandonada no duplica el cargo
        if (repository.takeOver(key, now, now.minus(ABANDONED_AFTER)) == 1) {
            return Optional.empty();
        }
        throw new ConflictException("Este pago ya se está procesando");
    }

    /** @return true si hay un cobro con tarjeta de este préstamo cuyo resultado aún no se conoce */
    public boolean hasOpenCharge(Long loanId) {
        return repository.countOpenCharges(loanId, "") > 0;
    }

    /** @return la respuesta original si la clave ya tiene resultado; vacío si es nueva o sigue sin él */
    public Optional<ProcessPaymentResponse> finished(String key, Long loanId, BigDecimal amount) {
        return repository.findByIdempotencyKey(key).flatMap(existing -> {
            if (!existing.getLoanId().equals(loanId) || existing.getAmount().compareTo(amount) != 0) {
                throw new ConflictException("La clave de idempotencia ya se usó en otro pago");
            }
            if (existing.getStatus() != PaymentStatus.PENDING) {
                return Optional.of(toResponse(existing, existing.getStatus(), existing.getResponseMessage()));
            }
            return existing.getMercadoPagoPaymentId() == null ? Optional.empty() : Optional.of(current(existing));
        });
    }

    /** El aviso de la pasarela actualiza los pagos, no la reserva: el resultado final se lee de ahí. */
    private ProcessPaymentResponse current(IdempotentPayment p) {
        return switch (repository.recordedStatus(p.getLoanId(), p.getMercadoPagoPaymentId()).orElse("")) {
            case "COMPLETED" -> toResponse(p, PaymentStatus.APPROVED, "Pago procesado exitosamente");
            case "CANCELLED" -> toResponse(p, PaymentStatus.REJECTED, "El pago fue rechazado");
            case "REFUNDED" -> toResponse(p, PaymentStatus.REJECTED, "El pago fue reembolsado");
            default -> toResponse(p, PaymentStatus.PENDING, p.getResponseMessage());
        };
    }

    /** Relaciona con su reserva el cargo de un cobro que quedó sin respuesta. */
    public void linkGatewayPayment(String key, Long loanId, String gatewayPaymentId) {
        repository.linkGatewayPayment(key, loanId, gatewayPaymentId);
    }

    public void complete(String key, String gatewayPaymentId, ProcessPaymentResponse response) {
        update(key, PaymentStatus.valueOf(response.getStatus().equals("REFUNDED") ? "REJECTED" : response.getStatus()),
                gatewayPaymentId, response.getMessage());
    }

    public void fail(String key, String message) {
        update(key, PaymentStatus.FAILED, null, message);
    }

    private void update(String key, PaymentStatus status, String gatewayPaymentId, String message) {
        IdempotentPayment payment = repository.findByIdempotencyKey(key).orElseThrow();
        payment.setStatus(status);
        payment.setMercadoPagoPaymentId(gatewayPaymentId);
        payment.setResponseMessage(message);
        repository.save(payment);
    }

    private static ProcessPaymentResponse toResponse(IdempotentPayment p, PaymentStatus status, String message) {
        boolean success = status == PaymentStatus.APPROVED || status == PaymentStatus.PENDING;
        return new ProcessPaymentResponse(success, message, p.getMercadoPagoPaymentId(), status.name(), null);
    }
}
