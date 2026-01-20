package com.afico.application.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * RefinanceLoanRequest DTO
 * Hexagonal Architecture: Input DTO for refinancing an existing loan
 * SRS v2.2: RN-03 (Rollover/Refinancing)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefinanceLoanRequest {

    @NotNull(message = "Original loan ID is required")
    @Positive(message = "Original loan ID must be positive")
    private Long originalLoanId;

    @NotNull(message = "New principal amount is required")
    @DecimalMin(value = "100.00", message = "Minimum loan amount is $100")
    @DecimalMax(value = "100000.00", message = "Maximum loan amount is $100,000")
    private BigDecimal newPrincipalAmount;

    @NotNull(message = "Interest rate is required")
    @DecimalMin(value = "0.0", message = "Interest rate cannot be negative")
    @DecimalMax(value = "100.0", message = "Interest rate cannot exceed 100%")
    private BigDecimal interestRate;

    @NotNull(message = "Frequency is required")
    @Pattern(regexp = "DAILY|WEEKLY", message = "Frequency must be DAILY or WEEKLY")
    private String frequency;

    @NotNull(message = "Number of installments is required")
    @Min(value = 1, message = "Minimum 1 installment")
    @Max(value = 365, message = "Maximum 365 installments")
    private Integer numberOfInstallments;

    @Size(max = 500, message = "Notes cannot exceed 500 characters")
    private String refinancingReason;
}
