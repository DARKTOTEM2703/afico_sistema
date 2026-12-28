package com.afico.infrastructure.adapters.out.persistence.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.afico.domain.model.User;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_code", unique = true, nullable = false, length = 20)
    private String paymentCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", nullable = false)
    private Loan loan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "collector_id")
    private User collector; // null en pagos automáticos (pasarela)

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /** Parte del monto aplicada al saldo; la diferencia contra amount es un excedente por conciliar. */
    @Column(name = "applied_amount", precision = 15, scale = 2)
    private BigDecimal appliedAmount;

    /** Id del pago en la pasarela. */
    @Column(name = "external_reference_id", length = 100)
    private String externalReferenceId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private String metadata;

    @Column(name = "payment_method", length = 20)
    private String paymentMethod; // EFECTIVO, TRANSFERENCIA, TARJETA, CHEQUE

    @Builder.Default
    @Column(name = "app_transaction_id", nullable = false, updatable = false)
    private UUID appTransactionId = UUID.randomUUID();

    @Builder.Default
    @Column(name = "payment_source", nullable = false, length = 20)
    private String paymentSource = "COLLECTOR";

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    // QR Validation
    @Column(name = "qr_code_used", length = 100)
    private String qrCodeUsed;

    @Column(name = "qr_validated")
    private Boolean qrValidated;

    @Column(name = "qr_validation_time")
    private LocalDateTime qrValidationTime;

    // GPS Validation
    @Column(name = "collector_latitude", precision = 10, scale = 7)
    private BigDecimal collectorLatitude;

    @Column(name = "collector_longitude", precision = 10, scale = 7)
    private BigDecimal collectorLongitude;

    @Column(name = "client_latitude", precision = 10, scale = 7)
    private BigDecimal clientLatitude;

    @Column(name = "client_longitude", precision = 10, scale = 7)
    private BigDecimal clientLongitude;

    @Column(name = "distance_meters", precision = 10, scale = 2)
    private BigDecimal distanceMeters;

    @Column(name = "gps_validated")
    private Boolean gpsValidated;

    @Column(name = "gps_validation_time")
    private LocalDateTime gpsValidationTime;

    // Receipt and Notes
    @Column(name = "receipt_image_url", columnDefinition = "TEXT")
    private String receiptImageUrl;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "confirmation_sent")
    private Boolean confirmationSent;

    @Column(name = "confirmation_sent_at")
    private LocalDateTime confirmationSentAt;

    // Metadata
    @Column(name = "status", length = 20)
    private String status; // PENDING, COMPLETED, CANCELLED, REFUNDED

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (paymentDate == null) {
            paymentDate = LocalDateTime.now();
        }
        if (status == null) {
            status = "COMPLETED";
        }
        if (qrValidated == null) {
            qrValidated = false;
        }
        if (gpsValidated == null) {
            gpsValidated = false;
        }
        if (confirmationSent == null) {
            confirmationSent = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Helper method to check if payment is fully validated
     */
    public boolean isFullyValidated() {
        return Boolean.TRUE.equals(qrValidated) && Boolean.TRUE.equals(gpsValidated);
    }
}
