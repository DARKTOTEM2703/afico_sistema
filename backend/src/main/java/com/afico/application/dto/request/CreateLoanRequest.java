package com.afico.application.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CreateLoanRequest DTO
 * Hexagonal Architecture: Input DTO for creating a new loan
 * Validates input data before reaching domain layer
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateLoanRequest {

    @NotNull(message = "Client ID is required")
    @NotBlank(message = "Client ID is required")
    @Pattern(regexp = "^[0-9]{1,18}$", message = "Invalid client ID format (numeric ID required)")
    private String clientId;

    @NotNull(message = "Principal amount is required")
    @DecimalMin(value = "100.00", message = "Minimum loan amount is $100")
    @DecimalMax(value = "100000.00", message = "Maximum loan amount is $100,000")
    private BigDecimal principalAmount;

    @NotNull(message = "Interest rate is required")
    @DecimalMin(value = "0.0", message = "Interest rate cannot be negative")
    @DecimalMax(value = "100.0", message = "Interest rate cannot exceed 100%")
    private BigDecimal interestRate;

    @NotNull(message = "Frequency is required")
    @Pattern(regexp = "DAILY|WEEKLY|BIWEEKLY|MONTHLY", message = "Frecuencia no soportada")
    private String frequency;

    @NotNull(message = "Number of installments is required")
    @Min(value = 1, message = "Minimum 1 installment")
    @Max(value = 365, message = "Maximum 365 installments")
    private Integer numberOfInstallments;

    @NotNull(message = "Start date is required")
    @FutureOrPresent(message = "Start date cannot be in the past")
    private LocalDate startDate;

    /** Cobrador asignado (opcional). */
    private java.util.UUID collectorId;
}
