package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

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
@Service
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

                // Create amortization schedule entry using domain constructor
                AmortizationSchedule installment = new AmortizationSchedule(
                    loan.getId(),
                    i,
                    currentDate,
                    paymentPerInstallment,
                    BigDecimal.ZERO
                );
                installment.setPaidAmount(BigDecimal.ZERO);
                installment.setStatus("PENDING");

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
     * Calculates days overdue for a loan based on unpaid installments
     * 
     * @param loan The loan to check
     * @return Number of days overdue (0 if not overdue)
     */
    public int calculateDaysOverdue(Loan loan) {
        if (loan.getSchedule() == null || loan.getSchedule().isEmpty()) {
            return 0;
        }
        
        LocalDate today = LocalDate.now();
        int maxDaysOverdue = 0;
        
        for (AmortizationSchedule installment : loan.getSchedule()) {
            // Only check unpaid or partially paid installments
            if (!"PAID".equals(installment.getStatus())) {
                LocalDate dueDate = installment.getDueDate();
                if (dueDate.isBefore(today)) {
                    int daysOverdue = (int) ChronoUnit.DAYS.between(dueDate, today);
                    maxDaysOverdue = Math.max(maxDaysOverdue, daysOverdue);
                }
            }
        }
        
        return maxDaysOverdue;
    }
    
    /**
     * Counts the number of overdue loans in a list
     * 
     * @param loans List of loans to check
     * @return Number of loans with overdue payments
     */
    public long countOverdueLoans(List<Loan> loans) {
        return loans.stream()
            .filter(loan -> calculateDaysOverdue(loan) > 0)
            .count();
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
        if (schedule.getPaidAmount().compareTo(schedule.getTotalAmount()) >= 0) {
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

        Loan newLoan = new Loan(
            previousLoan.getClientId(),
            outstandingBalance,
            newInterestRate,
            newFrequency,
            newNumberOfInstallments,
            LocalDate.now()
        );
        newLoan.setStatus("ACTIVE");
        newLoan.setPreviousLoanId(previousLoan.getId());
        newLoan.setRolloverBalance(outstandingBalance);
        newLoan.setRolloverDate(LocalDate.now());

        log.info("New refinanced loan created (unsaved) for client: {}", newLoan.getClientId());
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
     * TODO: This method requires a LoanRepository dependency to function.
     * Currently commented out to allow compilation. Will be implemented
     * in infrastructure layer as an Application Service.
     *
     * @param clientId The client requesting the loan
     * @param requestedAmount The requested loan amount
     * @return true if client is eligible, false otherwise
     */
    /* TEMPORARILY DISABLED - REQUIRES REPOSITORY
    public boolean validateLoanEligibility(java.util.UUID clientId, BigDecimal requestedAmount) {
        log.debug("Validating loan eligibility for client: {}, amount: {}", clientId, requestedAmount);
        
        // 1. Check for active defaulted loans
        List<Loan> activeLoans = loanRepository.findByClientIdAndStatus(clientId, "ACTIVE");
        for (Loan loan : activeLoans) {
            if (loan.getDaysOverdue() != null && loan.getDaysOverdue() > 30) {
                log.warn("Client has active defaulted loan: {}", loan.getId());
                return false;
            }
        }
        
        // 2. Verify client has no more than 3 active loans
        if (activeLoans.size() >= 3) {
            log.warn("Client has too many active loans: {}", activeLoans.size());
            return false;
        }
        
        // 3. Calculate total outstanding debt
        BigDecimal totalDebt = activeLoans.stream()
            .map(Loan::getBalance)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // 4. Validate debt-to-income ratio (max 40%)
        // Assuming max loan amount implies income capacity
        BigDecimal maxAllowedDebt = new BigDecimal("50000"); // Placeholder - should come from client profile
        BigDecimal projectedDebt = totalDebt.add(requestedAmount);
        
        if (projectedDebt.compareTo(maxAllowedDebt) > 0) {
            log.warn("Projected debt {} exceeds maximum allowed {}", projectedDebt, maxAllowedDebt);
            return false;
        }
        
        // 5. Validate requested amount is within limits
        BigDecimal minLoanAmount = new BigDecimal("100");
        BigDecimal maxLoanAmount = new BigDecimal("50000");
        
        if (requestedAmount.compareTo(minLoanAmount) < 0 || 
            requestedAmount.compareTo(maxLoanAmount) > 0) {
            log.warn("Requested amount {} outside allowed range [{}, {}]", 
                requestedAmount, minLoanAmount, maxLoanAmount);
            return false;
        }
        
        // 6. Check payment history (if client has previous loans)
        List<Loan> completedLoans = loanRepository.findByClientIdAndStatus(clientId, "PAID_OFF");
        long defaultedLoans = completedLoans.stream()
            .filter(loan -> loan.getDaysOverdue() != null && loan.getDaysOverdue() > 60)
            .count();
        
        if (defaultedLoans > 0) {
            log.warn("Client has {} previously defaulted loans", defaultedLoans);
            return false;
        }
        
        log.info("Client {} is eligible for loan amount: {}", clientId, requestedAmount);
        return true;
    }
    */
}
