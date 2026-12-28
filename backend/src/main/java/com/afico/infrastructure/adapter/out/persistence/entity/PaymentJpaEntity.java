package com.afico.infrastructure.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "loan_id", nullable = false)
    private Long loanId;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "collector_id")
    private UUID collectorId;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "payment_date")
    private LocalDateTime paymentDate;

    @Column(name = "collector_latitude", precision = 10, scale = 7)
    private BigDecimal collectorLatitude;

    @Column(name = "collector_longitude", precision = 10, scale = 7)
    private BigDecimal collectorLongitude;

    @Column(name = "status", length = 20)
    private String status;

    @Column(name = "payment_method", length = 20)
    private String paymentMethod;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "payment_source", nullable = false, length = 20)
    private String paymentSource;

    @Column(name = "app_transaction_id", nullable = false)
    private UUID appTransactionId;

    @Column(name = "is_synced", nullable = false)
    private Boolean isSynced;

    @Column(name = "external_reference_id", length = 100)
    private String externalReferenceId;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private String metadata;
}
