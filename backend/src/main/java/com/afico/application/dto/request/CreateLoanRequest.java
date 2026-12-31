package com.afico.application.dto.request;

import com.afico.application.dto.LoanConditions;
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

    /** AMORTIZED (por omisión): cuota fija sobre saldos, tasa anual. FLAT: cargo fijo sobre el capital. */
    @Pattern(regexp = "AMORTIZED|FLAT", message = "Método de cálculo no soportado")
    private String interestMethod;

    /** Se indica el plazo en meses o el número de cuotas. */
    @Min(value = 1, message = "El plazo mínimo es 1 mes")
    @Max(value = 360, message = "El plazo máximo es 360 meses")
    private Integer termMonths;

    @Min(value = 1, message = "Minimum 1 installment")
    @Max(value = 365, message = "Maximum 365 installments")
    private Integer numberOfInstallments;

    /** Fecha del primer pago. Obligatoria en cargo fijo; sobre saldos, sin ella es un periodo después. */
    @FutureOrPresent(message = "Start date cannot be in the past")
    private LocalDate startDate;

    /** Cobrador asignado (opcional). */
    private java.util.UUID collectorId;

    /** Identifica el envío (opcional): repetirlo devuelve el mismo préstamo en vez de crear otro. */
    private java.util.UUID requestId;

    @AssertTrue(message = "Start date is required")
    public boolean isStartDateGivenForFlat() {
        return startDate != null || !"FLAT".equals(interestMethod);
    }

    /** Lo que se pidió, para no confundir un reenvío con otro préstamo que reutilice el identificador. */
    public String fingerprint() {
        LoanConditions c = conditions();
        return String.join("|", clientId, c.principal().stripTrailingZeros().toPlainString(),
                c.interestRate().stripTrailingZeros().toPlainString(), String.valueOf(c.frequency()),
                String.valueOf(c.method()), String.valueOf(c.installments()), String.valueOf(startDate),
                String.valueOf(collectorId));
    }

    public LoanConditions conditions() {
        return LoanConditions.of(principalAmount, interestRate, frequency, interestMethod, numberOfInstallments,
                termMonths);
    }
}
