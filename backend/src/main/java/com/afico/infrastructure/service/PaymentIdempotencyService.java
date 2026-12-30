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
 * Evita cobrar dos veces la misma tarjeta. La clave se reserva con un INSERT único antes de llamar a la
 * pasarela: si dos solicitudes llegan a la vez, solo una obtiene la reserva.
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
        if (repository.insertIfAbsent(key, loanId, amount, now) == 1) {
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

    /** @return la respuesta original si la clave ya tiene resultado; vacío si es nueva o sigue sin él */
    public Optional<ProcessPaymentResponse> finished(String key, Long loanId, BigDecimal amount) {
        return repository.findByIdempotencyKey(key).flatMap(existing -> {
            if (!existing.getLoanId().equals(loanId) || existing.getAmount().compareTo(amount) != 0) {
                throw new ConflictException("La clave de idempotencia ya se usó en otro pago");
            }
            boolean hasResult = existing.getStatus() != PaymentStatus.PENDING || existing.getMercadoPagoPaymentId() != null;
            return hasResult ? Optional.of(toResponse(existing)) : Optional.empty();
        });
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

    private static ProcessPaymentResponse toResponse(IdempotentPayment p) {
        boolean success = p.getStatus() == PaymentStatus.APPROVED || p.getStatus() == PaymentStatus.PENDING;
        return new ProcessPaymentResponse(success, p.getResponseMessage(), p.getMercadoPagoPaymentId(),
                p.getStatus().name(), null);
    }
}
