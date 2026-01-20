package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * LoanService - Domain Service implementing core loan business logic
 * Pure domain logic with no Spring annotations.
 *
 * RN-01: Sunday Exclusion - For DAILY frequency, strictly skip Sundays in schedule generation.
 * RN-02: Traffic Light Status - Calculate payment status colors (Green/Yellow/Red)
 * RN-03: Rollover/Refinancing - Handle refinancing by closing previous loan balance.
 */
@Slf4j
public class LoanService {

    /**
     * Generates the amortization schedule for a loan.
     *
     * RN-01 Implementation: If frequency is DAILY, skip Sundays entirely.
     * For WEEKLY and MONTHLY frequencies, use standard date arithmetic.
     * ALL frequencies skip Sundays when a calculated due date falls on Sunday.
     *
     * @param loan The loan for which to generate the schedule
     * @return List of AmortizationSchedule items
     */
    public List<AmortizationSchedule> generateAmortizationSchedule(Loan loan) {
        log.debug("Generating amortization schedule for loan: {}, frequency: {}, installments: {}",
                loan.getId(), loan.getFrequency(), loan.getNumberOfInstallments());

        List<AmortizationSchedule> schedule = new ArrayList<>();

        // Calculate payment amount per installment (straight-line amortization)
        BigDecimal totalPayable = loan.getTotalPayableAmount();
        BigDecimal paymentPerInstallment = totalPayable
                .divide(BigDecimal.valueOf(loan.getNumberOfInstallments()), 2, RoundingMode.HALF_UP);

        LocalDate currentDate = loan.getStartDate();

        for (int i = 1; i <= loan.getNumberOfInstallments(); i++) {
            // Calculate next due date based on frequency
            if (i > 1) {
                currentDate = calculateNextDueDate(currentDate, loan.getFrequency());
            }

            // RN-01: Skip Sundays for ALL frequencies
            currentDate = skipSundays(currentDate);

            // Create amortization schedule entry
            AmortizationSchedule installment = AmortizationSchedule.builder()
                    .id(UUID.randomUUID())
                    .loanId(loan.getId())
                    .installmentNumber(i)
                    .dueDate(currentDate)
                    .expectedAmount(paymentPerInstallment)
                    .paidAmount(BigDecimal.ZERO)
                    .status("PENDING")
                    .statusColor("GREEN")  // Default to GREEN, updated dynamically
                    .build();

            schedule.add(installment);
            log.debug("Generated installment {}: due_date = {}, amount = {}",
                    i, currentDate, paymentPerInstallment);
        }

        loan.setSchedule(schedule);
        loan.setEndDate(currentDate);
        return schedule;
    }

    /**
     * Calculate next due date based on frequency.
     *
     * @param currentDate The current due date
     * @param frequency The frequency (DAILY, WEEKLY, MONTHLY)
     * @return The next due date
     */
    private LocalDate calculateNextDueDate(LocalDate currentDate, String frequency) {
        return switch (frequency) {
            case "DAILY" -> currentDate.plusDays(1);
            case "WEEKLY" -> currentDate.plusWeeks(1);
            case "MONTHLY" -> currentDate.plusMonths(1);
            default -> throw new IllegalArgumentException("Unknown frequency: " + frequency);
        };
    }

    /**
     * RN-01: Skips Sundays for DAILY payment schedules
     * If the given date is Sunday, moves to Monday. Otherwise returns the same date.
     *
     * @param date The date to check
     * @return The date adjusted to skip Sunday if necessary
     */
    private LocalDate skipSundays(LocalDate date) {
        while (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            log.debug("Skipping Sunday: {}", date);
            date = date.plusDays(1);
        }
        return date;
    }

    /**
     * RN-02: Calculate traffic light status (color) based on payment status
     * Verde (Green): On time or paid
     * Amarillo (Yellow): In grace period (up to 7 days overdue)
     * Rojo (Red): Severely overdue (>7 days)
     *
     * @param schedule The amortization schedule entry
     * @param gracePeriodDays Days allowed before marking as overdue (default: 7)
     * @return Status color: "GREEN", "YELLOW", or "RED"
     */
    public String calculateStatusColor(AmortizationSchedule schedule, int gracePeriodDays) {
        LocalDate today = LocalDate.now();

        // Check if fully paid
        if (schedule.getPaidAmount().compareTo(schedule.getExpectedAmount()) >= 0) {
            return "GREEN";
        }

        // Check if not yet due
        if (today.isBefore(schedule.getDueDate())) {
            return "GREEN";
        }

        // Calculate days overdue
        long daysOverdue = ChronoUnit.DAYS.between(schedule.getDueDate(), today);

        if (daysOverdue <= gracePeriodDays) {
            return "YELLOW";  // Grace period
        } else {
            return "RED";  // Severely overdue
        }
    }

    /**
     * RN-03: Handles loan refinancing/rollover
     * Closes the previous loan and creates a new loan with the outstanding balance as principal.
     *
     * @param previousLoan The loan being refinanced
     * @param outstandingBalance The balance to be carried forward
     * @param newFrequency The frequency for the new loan (may differ from original)
     * @param newNumberOfInstallments Number of installments for the new loan
     * @param newInterestRate The interest rate for the new loan
     * @return A new Loan with rollover parameters set
     */
    public Loan handleLoanRefinancing(Loan previousLoan, BigDecimal outstandingBalance,
                                      String newFrequency, int newNumberOfInstallments,
                                      BigDecimal newInterestRate) {
        log.info("Refinancing loan {} with outstanding balance: {}", previousLoan.getId(), outstandingBalance);

        Loan newLoan = Loan.builder()
                .clientId(previousLoan.getClientId())
                .principalAmount(outstandingBalance)
                .totalPayableAmount(outstandingBalance.multiply(BigDecimal.ONE.add(newInterestRate.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP))))
                .interestRate(newInterestRate)
                .frequency(newFrequency)
                .startDate(LocalDate.now())
                .numberOfInstallments(newNumberOfInstallments)
                .status("ACTIVE")
                .previousLoanId(previousLoan.getId())
                .build();

        log.info("New refinanced loan created with ID: {}", newLoan.getId());
        return newLoan;
    }

    /**
     * Calculates remaining balance for a loan
     *
     * @param loan The loan to check
     * @param totalPaymentsReceived Total amount paid so far
     * @return The outstanding balance
     */
    public BigDecimal calculateOutstandingBalance(Loan loan, BigDecimal totalPaymentsReceived) {
        return loan.getPrincipalAmount().subtract(totalPaymentsReceived);
    }

    /**
     * Validates loan parameters before creating it.
     *
     * @param loan The loan to validate
     * @throws IllegalArgumentException if validation fails
     */
    public void validateLoan(Loan loan) {
        if (loan.getPrincipalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Principal amount must be positive");
        }

        if (loan.getNumberOfInstallments() <= 0) {
            throw new IllegalArgumentException("Number of installments must be positive");
        }

        if (loan.getStartDate() == null) {
            throw new IllegalArgumentException("Start date is required");
        }

        if (loan.getStartDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Start date cannot be in the past");
        }

        if (loan.getFrequency() == null) {
            throw new IllegalArgumentException("Frequency is required");
        }

        log.info("Loan validation passed for loan: {}", loan.getId());
    }

    /**
     * Validates loan eligibility before approval
     *
     * @param clientId The client requesting the loan
     * @param requestedAmount The requested loan amount
     * @return true if client is eligible, false otherwise
     */
    public boolean validateLoanEligibility(Long clientId, BigDecimal requestedAmount) {
        // TODO: Verify client credit score
        // TODO: Check client payment history
        // TODO: Validate income-to-debt ratio
        // TODO: Check for existing defaults or delinquencies
        log.debug("Validating loan eligibility for client: {}, amount: {}", clientId, requestedAmount);
        return true; // Placeholder
    }
}
