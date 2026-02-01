package com.afico.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Loan Domain Model - Pure domain entity (No Spring annotations)
 * Represents a loan product with its core business rules.
 *
 * RN-01: Daily frequency must skip Sundays in schedule generation.
 * RN-03: Rollover/Refinancing support for loan closure and new balance.
 */
public class Loan {

    private UUID id;
    private UUID clientId;
    private BigDecimal principalAmount;
    private BigDecimal approvedAmount;
    private BigDecimal interestRate; // Annual interest rate (%)
    private String frequency; // DAILY, WEEKLY, MONTHLY
    private int numberOfInstallments;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status; // ACTIVE, PAID_OFF, DEFAULTED, ROLLED_OVER, CLOSED
    private BigDecimal totalPaid;
    private BigDecimal outstandingBalance;

    // RN-03: Rollover/Refinancing support
    private UUID previousLoanId; // Reference to the loan being refinanced
    private BigDecimal rolloverBalance; // Balance carried forward from previous loan
    private LocalDate rolloverDate;

    private List<AmortizationSchedule> schedule = new ArrayList<>();
    private LocalDate createdDate;

    // Constructors
    public Loan() {
    }

    public Loan(UUID clientId, BigDecimal principalAmount, BigDecimal interestRate,
                String frequency, int numberOfInstallments, LocalDate startDate) {
        this.clientId = clientId;
        this.principalAmount = principalAmount;
        this.approvedAmount = principalAmount;
        this.interestRate = interestRate;
        this.frequency = frequency;
        this.numberOfInstallments = numberOfInstallments;
        this.startDate = startDate;
        this.status = "ACTIVE";
        this.totalPaid = BigDecimal.ZERO;
        this.outstandingBalance = principalAmount;
        this.createdDate = LocalDate.now();
    }

    // Getters and Setters
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getClientId() {
        return clientId;
    }

    public void setClientId(UUID clientId) {
        this.clientId = clientId;
    }

    public BigDecimal getPrincipalAmount() {
        return principalAmount;
    }

    public void setPrincipalAmount(BigDecimal principalAmount) {
        this.principalAmount = principalAmount;
    }

    public BigDecimal getApprovedAmount() {
        return approvedAmount;
    }

    public void setApprovedAmount(BigDecimal approvedAmount) {
        this.approvedAmount = approvedAmount;
    }

    public BigDecimal getInterestRate() {
        return interestRate;
    }

    public void setInterestRate(BigDecimal interestRate) {
        this.interestRate = interestRate;
    }

    public String getFrequency() {
        return frequency;
    }

    public void setFrequency(String frequency) {
        this.frequency = frequency;
    }

    public int getNumberOfInstallments() {
        return numberOfInstallments;
    }

    public void setNumberOfInstallments(int numberOfInstallments) {
        this.numberOfInstallments = numberOfInstallments;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getTotalPaid() {
        return totalPaid;
    }

    public void setTotalPaid(BigDecimal totalPaid) {
        this.totalPaid = totalPaid;
    }

    public BigDecimal getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(BigDecimal outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public UUID getPreviousLoanId() {
        return previousLoanId;
    }

    public void setPreviousLoanId(UUID previousLoanId) {
        this.previousLoanId = previousLoanId;
    }

    public BigDecimal getRolloverBalance() {
        return rolloverBalance;
    }

    public void setRolloverBalance(BigDecimal rolloverBalance) {
        this.rolloverBalance = rolloverBalance;
    }

    public LocalDate getRolloverDate() {
        return rolloverDate;
    }

    public void setRolloverDate(LocalDate rolloverDate) {
        this.rolloverDate = rolloverDate;
    }

    public List<AmortizationSchedule> getSchedule() {
        return schedule;
    }

    public void setSchedule(List<AmortizationSchedule> schedule) {
        this.schedule = schedule;
    }

    public LocalDate getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDate createdDate) {
        this.createdDate = createdDate;
    }

    // ==================== Calculated Business Methods ====================

    /**
     * Calculates the total payable amount including principal and interest
     * Formula: Principal + (Principal × Annual Interest Rate / 100)
     *
     * @return Total amount to be paid over the loan lifetime
     */
    public BigDecimal getTotalPayableAmount() {
        // Total Payable = Principal + Interest
        // Interest = Principal × (Annual Rate / 100)
        BigDecimal interest = principalAmount
                .multiply(interestRate)
                .divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
        return principalAmount.add(interest);
    }

    /**
     * Calculates the total interest amount
     * Formula: Principal × (Annual Interest Rate / 100)
     *
     * @return Total interest to be charged over the loan lifetime
     */
    public BigDecimal getTotalInterest() {
        return principalAmount
                .multiply(interestRate)
                .divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Calculates days overdue from endDate to now
     * Returns null if loan is not past due
     *
     * @return Number of days overdue, or null if not overdue
     */
    public Integer getDaysOverdue() {
        if (endDate == null || !"ACTIVE".equals(status)) {
            return null;
        }
        LocalDate now = LocalDate.now();
        if (now.isAfter(endDate)) {
            return (int) java.time.temporal.ChronoUnit.DAYS.between(endDate, now);
        }
        return null;
    }

    /**
     * Returns the outstanding balance (alias for getOutstandingBalance)
     * Maintained for compatibility with service layer
     *
     * @return Current outstanding balance
     */
    public BigDecimal getBalance() {
        return outstandingBalance != null ? outstandingBalance : BigDecimal.ZERO;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Loan loan = (Loan) o;
        return Objects.equals(id, loan.id) && Objects.equals(clientId, loan.clientId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, clientId);
    }

    @Override
    public String toString() {
        return "Loan{" +
                "id=" + id +
                ", clientId=" + clientId +
                ", principalAmount=" + principalAmount +
                ", status='" + status + '\'' +
                ", frequency='" + frequency + '\'' +
                '}';
    }
}
