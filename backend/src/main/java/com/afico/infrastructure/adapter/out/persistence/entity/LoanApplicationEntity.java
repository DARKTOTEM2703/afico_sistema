package com.afico.infrastructure.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "loan_applications")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanApplicationEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(name = "client_id", columnDefinition = "uuid")
    private UUID clientId;

    private String fullName;
    private String firstName;
    private String lastName;
    private String phone;
    private String rfc;

    @Column(columnDefinition = "text", nullable = false)
    private String address;

    @Column(name = "geo_lat", precision = 10, scale = 8, nullable = false)
    private BigDecimal geoLat;

    @Column(name = "geo_lng", precision = 11, scale = 8, nullable = false)
    private BigDecimal geoLng;

    @Column(columnDefinition = "text")
    private String ineFrontUrl;

    @Column(columnDefinition = "text")
    private String ineBackUrl;

    @Column(columnDefinition = "text")
    private String shopPhotoUrl;

    @Column(columnDefinition = "text")
    private String proofOfAddressUrl;

    @Column(precision = 14, scale = 2)
    private BigDecimal requestedAmount;

    private String paymentPlan;

    @Column(columnDefinition = "text")
    private String customPlanDescription;

    private String status;

    @Column(name = "reviewed_by", columnDefinition = "uuid")
    private UUID reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(columnDefinition = "text")
    private String rejectionReason;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
