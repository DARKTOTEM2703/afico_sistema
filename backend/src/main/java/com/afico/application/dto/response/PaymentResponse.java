package com.afico.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PaymentResponse DTO
 * Hexagonal Architecture: Output DTO for payment data
 * SRS v2.2: RF-06 (GPS tracking), CE-01 (partial payments)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    private Long id;
    private Long loanId;
    private Integer installmentNumber;
    
    private BigDecimal amount;
    private BigDecimal expectedAmount;
    private BigDecimal remainingAmount; // CE-01: Partial payment tracking
    
    private LocalDate paymentDate;
    private LocalDate dueDate;
    private String paymentMethod;
    
    // RN-02: Traffic light status
    private String status; // PAID, PARTIAL, OVERDUE, PENDING
    
    // RF-06: GPS tracking
    private Double gpsLatitude;
    private Double gpsLongitude;
    private Double gpsAccuracy;
    
    private String notes;
    private String collectorName;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
