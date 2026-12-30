package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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

        // Cuotas iguales redondeadas hacia abajo; la última absorbe los centavos para que la suma sea exacta
        int count = loan.getNumberOfInstallments();
        BigDecimal installmentAmount = loan.getInstallmentAmount();
        BigDecimal installmentInterest = loan.getTotalInterest()
                .divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal allButLast = BigDecimal.valueOf(count - 1L);

        LocalDate currentDate = loan.getStartDate();

        for (int i = 1; i <= count; i++) {
            if (i > 1) {
                // La mensual se cuenta desde el inicio: un domingo o un febrero no recorre las siguientes
                currentDate = "MONTHLY".equals(loan.getFrequency()) ? loan.getStartDate().plusMonths(i - 1L)
                        : calculateNextDueDate(currentDate, loan.getFrequency());
            }
            // RN-01: Skip Sundays for ALL frequencies
            currentDate = skipSundays(currentDate);

            boolean last = i == count;
            BigDecimal amount = last
                    ? loan.getTotalPayableAmount().subtract(installmentAmount.multiply(allButLast))
                    : installmentAmount;
            BigDecimal interest = last
                    ? loan.getTotalInterest().subtract(installmentInterest.multiply(allButLast))
                    : installmentInterest;

            schedule.add(new AmortizationSchedule(loan.getId(), i, currentDate, amount.subtract(interest), interest));
        }

        loan.setSchedule(schedule);
        loan.setEndDate(currentDate);
        loan.refreshNextPaymentDate();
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
            case "BIWEEKLY" -> currentDate.plusWeeks(2);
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
        newLoan.setCollectorId(previousLoan.getCollectorId());

        log.info("New refinanced loan created (unsaved) for client: {}", newLoan.getClientId());
        return newLoan;
    }
}
