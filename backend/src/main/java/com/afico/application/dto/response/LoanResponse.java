package com.afico.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.afico.domain.model.AmortizationSchedule;

/**
 * LoanResponse DTO
 * Hexagonal Architecture: Output DTO for loan data
 * Prevents exposing internal domain entities directly
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanResponse {

    private String id;  // UUID as string for JSON
    private String clientId;
    private String clientName;
    private String clientAddress;
    
    private BigDecimal principalAmount;
    private BigDecimal interestRate;
    private BigDecimal totalAmount;
    private BigDecimal totalInterest;
    private BigDecimal remainingBalance;
    
    private String frequency; // DAILY, WEEKLY
    private Integer numberOfInstallments;
    private Integer paidInstallments;
    
    private LocalDate startDate;
    private LocalDate endDate;
    private String status; // PENDING, ACTIVE, PAID, OVERDUE, REFINANCED
    
    // RN-03: Refinancing tracking
    private String previousLoanId;
    private BigDecimal rolloverBalance;
    private LocalDate rolloverDate;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version; // CE-05: Optimistic locking
    private List<AmortizationSchedule> schedule;
}
