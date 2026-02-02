package com.afico.infrastructure.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO para un item del amortization schedule
 * Usado en el calendario visual de pagos
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AmortizationScheduleItemResponse {
    private Integer installmentNumber;
    private LocalDate dueDate;
    private BigDecimal amount;
    private String status;           // PENDING, PAID, OVERDUE
    private LocalDate paymentDate;
    private BigDecimal paidAmount;
    private Boolean isSunday;        // Para marcar domingos diferente en UI
    private Integer dayOfMonth;
    private String dayOfWeek;
}
