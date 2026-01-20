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

    @NotNull(message = "Loan ID is required")
    @Positive(message = "Loan ID must be positive")
    private Long loanId;

    @NotNull(message = "Installment number is required")
    @Positive(message = "Installment number must be positive")
    private Integer installmentNumber;

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than zero")
    private BigDecimal amount;

    @NotNull(message = "Payment date is required")
    @PastOrPresent(message = "Payment date cannot be in the future")
    private LocalDate paymentDate;

    @NotBlank(message = "Payment method is required")
    @Pattern(regexp = "CASH|BANK_TRANSFER|MERCADO_PAGO|STRIPE|OXXO", 
             message = "Invalid payment method")
    private String paymentMethod;

    // RF-06: GPS Coordinates for field collection (Cobrador app)
    @DecimalMin(value = "-90.0", message = "Invalid latitude")
    @DecimalMax(value = "90.0", message = "Invalid latitude")
    private Double gpsLatitude;

    @DecimalMin(value = "-180.0", message = "Invalid longitude")
    @DecimalMax(value = "180.0", message = "Invalid longitude")
    private Double gpsLongitude;

    @Size(max = 500, message = "Notes cannot exceed 500 characters")
    private String notes;

    // CE-03: Offline sync support
    @Size(max = 36, message = "Invalid UUID format")
    private String temporaryId; // UUID for offline payments
}
