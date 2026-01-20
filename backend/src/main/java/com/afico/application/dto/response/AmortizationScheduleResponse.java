package com.afico.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * AmortizationScheduleResponse DTO
 * Hexagonal Architecture: Output DTO for amortization schedule
 * SRS v2.2: RN-01 (Daily/Weekly frequency), RN-02 (Traffic light)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmortizationScheduleResponse {

    private Long loanId;
    private List<InstallmentResponse> installments;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InstallmentResponse {
        
        private Integer installmentNumber;
        private LocalDate dueDate;
        private BigDecimal amount;
        private BigDecimal principalAmount;
        private BigDecimal interestAmount;
        private BigDecimal remainingBalance;
        
        // RN-02: Traffic light status
        private String status; // PAID, PARTIAL, OVERDUE, PENDING, CURRENT, HOLIDAY
        private String statusColor; // GREEN, RED, BLUE, YELLOW, WHITE, STRIKETHROUGH
        
        private BigDecimal paidAmount;
        private LocalDate paidDate;
        private Boolean isHoliday; // RN-01: Sundays excluded
    }
}
