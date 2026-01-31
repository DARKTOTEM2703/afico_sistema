package com.afico.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Payment Domain Model - Pure domain entity (No Spring annotations)
 * Represents a payment transaction against a loan.
 *
 * RF-06 (Audit): Includes GPS coordinates (gpsLat, gpsLng) for audit trail.
 */
public class Payment {

    private UUID id;
    private UUID loanId;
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

    // Constructors
    public Payment() {
    }

    public Payment(UUID loanId, BigDecimal amount, LocalDateTime paymentDate,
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
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getLoanId() {
        return loanId;
    }

    public void setLoanId(UUID loanId) {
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
