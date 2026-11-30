package com.afico.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Payment Domain Model - Pure domain entity (No Spring annotations)
 * Represents a payment transaction against a loan.
 *
 * RF-06 (Audit): Includes GPS coordinates (gpsLat, gpsLng) for audit trail.
 */
public class Payment {

    private Long id;
    private Long loanId;
    private BigDecimal amount;
    private LocalDateTime paymentDate;
    private String paymentMethod; // TRANSFER, CHECK, CASH, etc.
    private String status; // PENDING, COMPLETED, FAILED, REVERSED
    private String description;

    // RF-06: GPS Coordinates for audit trail
    private Double gpsLat;
    private Double gpsLng;

    private LocalDateTime createdAt;
    private String createdBy;

    // Trazabilidad: quien origino el pago
    public static final String SOURCE_COLLECTOR = "COLLECTOR";
    public static final String SOURCE_AUTOMATIC = "AUTOMATIC";
    private String source = SOURCE_COLLECTOR;
    private java.util.UUID collectorId; // obligatorio si source = COLLECTOR

    // Sincronizacion y conciliacion
    private java.util.UUID appTransactionId = java.util.UUID.randomUUID();
    private Boolean synced = Boolean.TRUE;
    private String externalReferenceId;
    private String metadata; // JSON

    // Constructors
    public Payment() {
    }

    public Payment(Long loanId, BigDecimal amount, LocalDateTime paymentDate,
                   String paymentMethod, Double gpsLat, Double gpsLng) {
        this.loanId = loanId;
        this.amount = amount;
        this.paymentDate = paymentDate;
        this.paymentMethod = paymentMethod;
        this.status = "PENDING";
        this.gpsLat = gpsLat;
        this.gpsLng = gpsLng;
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getLoanId() {
        return loanId;
    }

    public void setLoanId(Long loanId) {
        this.loanId = loanId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = paymentDate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Double getGpsLat() {
        return gpsLat;
    }

    public void setGpsLat(Double gpsLat) {
        this.gpsLat = gpsLat;
    }

    public Double getGpsLng() {
        return gpsLng;
    }

    public void setGpsLng(Double gpsLng) {
        this.gpsLng = gpsLng;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public java.util.UUID getCollectorId() { return collectorId; }
    public void setCollectorId(java.util.UUID collectorId) { this.collectorId = collectorId; }

    public java.util.UUID getAppTransactionId() { return appTransactionId; }
    public void setAppTransactionId(java.util.UUID appTransactionId) { this.appTransactionId = appTransactionId; }

    public Boolean getSynced() { return synced; }
    public void setSynced(Boolean synced) { this.synced = synced; }

    public String getExternalReferenceId() { return externalReferenceId; }
    public void setExternalReferenceId(String externalReferenceId) { this.externalReferenceId = externalReferenceId; }

    public String getMetadata() { return metadata; }
    public void setMetadata(String metadata) { this.metadata = metadata; }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Payment payment = (Payment) o;
        return Objects.equals(id, payment.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Payment{" +
                "id=" + id +
                ", loanId=" + loanId +
                ", amount=" + amount +
                ", paymentDate=" + paymentDate +
                ", status='" + status + '\'' +
                ", gpsLat=" + gpsLat +
                ", gpsLng=" + gpsLng +
                '}';
    }
}
