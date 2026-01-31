package com.afico.application.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ProcessPaymentRequest DTO
 * Hexagonal Architecture: Input DTO for processing a payment
 * SRS v2.2: RF-06 (GPS tracking), CE-01 (partial payments)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessPaymentRequest {

    // loanId comes from path when using POST /loans/{loanId}/payments
    private String loanId;

    // Optional - if null, payment applies to next unpaid installment
    private Integer installmentNumber;

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than zero")
    private BigDecimal amount;

    // Optional - defaults to now if null
    @PastOrPresent(message = "Payment date cannot be in the future")
    private LocalDate paymentDate;

    @NotBlank(message = "Payment method is required")
    @Pattern(regexp = "CASH|BANK_TRANSFER|MERCADO_PAGO|STRIPE|OXXO", 
             message = "Invalid payment method")
    private String paymentMethod;

    // RF-06: GPS Coordinates for field collection (Cobrador app) - optional
    private Double gpsLatitude;

    private Double gpsLongitude;

    @Size(max = 500, message = "Notes cannot exceed 500 characters")
    private String notes;

    // CE-03: Offline sync support
    @Size(max = 36, message = "Invalid UUID format")
    private String temporaryId; // UUID for offline payments
}
