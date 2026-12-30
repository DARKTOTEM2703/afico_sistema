package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.SavePaymentPort;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Payment;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PaymentPersistenceAdapter implements SavePaymentPort {

    private final PaymentRepository repository;
    private final LoanRepository loanRepository;
    private final UserRepository userRepository;

    @Override
    public Payment savePayment(Payment payment) {
        var entity = payment.getId() == null ? newEntity(payment) : repository.findById(payment.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado: " + payment.getId()));
        entity.setStatus(toDbStatus(payment.getStatus()));
        entity.setAppliedAmount(payment.getAppliedAmount());
        entity.setNotes(payment.getDescription());
        entity.setMetadata(payment.getMetadata());
        return toDomain(repository.save(entity));
    }

    @Override
    public List<Payment> findByLoanId(Long loanId) {
        return repository.findByLoanIdOrderByPaymentDateDesc(loanId).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Payment> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByAppTransactionId(UUID appTransactionId) {
        return repository.findByAppTransactionId(appTransactionId).map(this::toDomain);
    }

    private com.afico.infrastructure.adapter.out.persistence.entity.Payment newEntity(Payment p) {
        if (Payment.SOURCE_COLLECTOR.equals(p.getSource()) && p.getCollectorId() == null) {
            throw new IllegalArgumentException("Un pago de cobrador requiere collectorId");
        }
        var loan = loanRepository.getReferenceById(p.getLoanId());
        LocalDateTime now = LocalDateTime.now();
        return com.afico.infrastructure.adapter.out.persistence.entity.Payment.builder()
                .paymentCode("PAY" + repository.nextPaymentNumber())
                .appTransactionId(p.getAppTransactionId())
                .paymentSource(p.getSource())
                .externalReferenceId(p.getExternalReferenceId())
                .loan(loan)
                .client(loan.getClient())
                .collector(p.getCollectorId() == null ? null : userRepository.getReferenceById(p.getCollectorId()))
                .amount(p.getAmount())
                .paymentMethod(toDbMethod(p.getPaymentMethod()))
                .paymentDate(p.getPaymentDate())
                .collectorLatitude(decimal(p.getGpsLat()))
                .collectorLongitude(decimal(p.getGpsLng()))
                .clientLatitude(decimal(p.getClientLat()))
                .clientLongitude(decimal(p.getClientLng()))
                .distanceMeters(decimal(p.getDistanceMeters()))
                .gpsValidated(p.isGpsValidated())
                .gpsValidationTime(p.getDistanceMeters() != null ? now : null)
                .qrCodeUsed(p.getQrCode())
                .qrValidated(p.isQrValidated())
                .qrValidationTime(p.getQrCode() != null ? now : null)
                .build();
    }

    private static BigDecimal decimal(Double value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }

    // La base restringe a EFECTIVO/TRANSFERENCIA/TARJETA/CHEQUE; aquí se traducen los alias de las APIs
    private static String toDbMethod(String method) {
        if (method == null) return "EFECTIVO";
        return switch (method.toUpperCase(Locale.ROOT)) {
            case "CASH", "OXXO", "EFECTIVO" -> "EFECTIVO";
            case "TRANSFER", "BANK_TRANSFER", "TRANSFERENCIA" -> "TRANSFERENCIA";
            case "CHECK", "CHEQUE" -> "CHEQUE";
            case "CARD", "MERCADOPAGO", "MERCADO_PAGO", "STRIPE", "TARJETA" -> "TARJETA";
            default -> throw new IllegalArgumentException("Método de pago no soportado: " + method);
        };
    }

    // La base permite PENDING/COMPLETED/CANCELLED/REFUNDED
    private static String toDbStatus(String status) {
        if (status == null) return Payment.STATUS_COMPLETED;
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PENDING" -> Payment.STATUS_PENDING;
            case "FAILED", "CANCELLED" -> Payment.STATUS_CANCELLED;
            case "REVERSED", "REFUNDED" -> Payment.STATUS_REFUNDED;
            default -> Payment.STATUS_COMPLETED;
        };
    }

    private Payment toDomain(com.afico.infrastructure.adapter.out.persistence.entity.Payment e) {
        Payment p = new Payment(e.getLoan().getId(), e.getAmount(), e.getPaymentDate(), e.getPaymentMethod(),
                number(e.getCollectorLatitude()), number(e.getCollectorLongitude()));
        p.setId(e.getId());
        p.setPaymentCode(e.getPaymentCode());
        p.setStatus(e.getStatus());
        p.setDescription(e.getNotes());
        p.setSource(e.getPaymentSource());
        p.setCollectorId(e.getCollector() != null ? e.getCollector().getId() : null);
        p.setAppTransactionId(e.getAppTransactionId());
        p.setExternalReferenceId(e.getExternalReferenceId());
        p.setMetadata(e.getMetadata());
        p.setAppliedAmount(e.getAppliedAmount());
        p.recordGpsCheck(number(e.getClientLatitude()), number(e.getClientLongitude()),
                number(e.getDistanceMeters()), Boolean.TRUE.equals(e.getGpsValidated()));
        p.recordQrCheck(e.getQrCodeUsed(), Boolean.TRUE.equals(e.getQrValidated()));
        return p;
    }

    private static Double number(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }
}
