package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * LoanService - Domain Service implementing core loan business logic
 * Pure domain logic with no Spring annotations.
 *
 * RN-01: Sunday Exclusion - For DAILY frequency, strictly skip Sundays in schedule generation.
 * RN-03: Rollover/Refinancing - Handle refinancing by closing previous loan balance.
 */
public class LoanService {

    /**
     * Generates the amortization schedule for a loan.
     *
     * RN-01 Implementation: If frequency is DAILY, skip Sundays entirely.
     * For WEEKLY and MONTHLY frequencies, use standard date arithmetic.
     *
     * @param loan The loan for which to generate the schedule
     * @return List of AmortizationSchedule items
     */
    public List<AmortizationSchedule> generateAmortizationSchedule(Loan loan) {
        List<AmortizationSchedule> schedule = new ArrayList<>();

        // TODO: Calculate principal and interest per installment
        // Based on: loan.getPrincipalAmount(), loan.getInterestRate(), loan.getNumberOfInstallments()
        // Using appropriate amortization method (linear, declining balance, etc.)

        BigDecimal principalPerInstallment = loan.getPrincipalAmount()
                .divide(BigDecimal.valueOf(loan.getNumberOfInstallments()), 2, BigDecimal.ROUND_HALF_UP);
        BigDecimal interestPerInstallment = BigDecimal.ZERO; // TODO: Calculate based on method

        LocalDate currentDate = loan.getStartDate();

        for (int i = 1; i <= loan.getNumberOfInstallments(); i++) {
            // RN-01: If DAILY frequency, skip Sundays
            if ("DAILY".equals(loan.getFrequency())) {
                currentDate = skipSundays(currentDate);
                currentDate = currentDate.plusDays(1);
            } else if ("WEEKLY".equals(loan.getFrequency())) {
                currentDate = currentDate.plusWeeks(1);
            } else if ("MONTHLY".equals(loan.getFrequency())) {
                currentDate = currentDate.plusMonths(1);
            }

            AmortizationSchedule installment = new AmortizationSchedule(
                    loan.getId(),
                    i,
                    currentDate,
                    principalPerInstallment,
                    interestPerInstallment
            );

            schedule.add(installment);
        }

        loan.setSchedule(schedule);
        loan.setEndDate(currentDate);
        return schedule;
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
            date = date.plusDays(1);
        }
        return date;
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
        // TODO: Validate that previous loan is in a refinanceable state
        // TODO: Ensure outstanding balance matches expected calculation

        Loan newLoan = new Loan(
                previousLoan.getClientId(),
                outstandingBalance,
                newInterestRate,
                newFrequency,
                newNumberOfInstallments,
                LocalDate.now()
        );

        // RN-03: Set rollover parameters
        newLoan.setPreviousLoanId(previousLoan.getId());
        newLoan.setRolloverBalance(outstandingBalance);
        newLoan.setRolloverDate(LocalDate.now());

        // TODO: Update previous loan status to ROLLED_OVER
        // TODO: Calculate and apply any fees or penalties for refinancing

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
        // TODO: Sum all schedule installment amounts
        // TODO: Subtract totalPaymentsReceived from total
        return loan.getPrincipalAmount().subtract(totalPaymentsReceived);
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
        return true; // Placeholder
    }
}
