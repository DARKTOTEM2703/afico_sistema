package com.afico.domain.model;

import com.afico.domain.service.InstallmentAllocator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Loan Domain Model - Pure domain entity (No Spring annotations)
 * Represents a loan product with its core business rules.
 *
 * RN-01: Daily frequency must skip Sundays in schedule generation.
 * RN-03: Rollover/Refinancing support for loan closure and new balance.
 */
public class Loan {

    private Long id;
    private Long clientId;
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
    private Long previousLoanId; // Reference to the loan being refinanced
    private BigDecimal rolloverBalance; // Balance carried forward from previous loan
    private LocalDate rolloverDate;

    private List<AmortizationSchedule> schedule = new ArrayList<>();
    private LocalDate createdDate;

    private String loanCode;
    private java.util.UUID collectorId; // cobrador asignado
    private LocalDate lastPaymentDate;
    private LocalDate nextPaymentDate; // vencimiento de la primera cuota sin cubrir

    // Constructors
    public Loan() {
    }

    public Loan(Long clientId, BigDecimal principalAmount, BigDecimal interestRate,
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
        // El cliente debe el total (capital + interés), no solo el capital
        this.outstandingBalance = getTotalPayableAmount();
        this.createdDate = LocalDate.now();
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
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

    public Long getPreviousLoanId() {
        return previousLoanId;
    }

    public void setPreviousLoanId(Long previousLoanId) {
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

    public String getLoanCode() {
        return loanCode;
    }

    public void setLoanCode(String loanCode) {
        this.loanCode = loanCode;
    }

    public java.util.UUID getCollectorId() {
        return collectorId;
    }

    public void setCollectorId(java.util.UUID collectorId) {
        this.collectorId = collectorId;
    }

    public LocalDate getLastPaymentDate() {
        return lastPaymentDate;
    }

    public void setLastPaymentDate(LocalDate lastPaymentDate) {
        this.lastPaymentDate = lastPaymentDate;
    }

    public LocalDate getNextPaymentDate() {
        return nextPaymentDate;
    }

    public void setNextPaymentDate(LocalDate nextPaymentDate) {
        this.nextPaymentDate = nextPaymentDate;
    }

    // ==================== Comportamiento ====================

    public boolean acceptsPayments() {
        return "ACTIVE".equals(status) || "OVERDUE".equals(status) || "DEFAULTED".equals(status);
    }

    /** Aplica un pago ya validado (applied <= saldo) a las cuotas y al saldo. */
    public void applyPayment(BigDecimal applied, LocalDate paidOn) {
        InstallmentAllocator.apply(schedule, applied, paidOn);
        totalPaid = totalPaid.add(applied);
        outstandingBalance = outstandingBalance.subtract(applied);
        lastPaymentDate = paidOn;
        if (outstandingBalance.signum() <= 0) {
            status = "PAID";
        }
        refreshNextPaymentDate();
    }

    /** Deshace un pago aplicado (reembolso o contracargo); un préstamo liquidado vuelve a estar activo. */
    public void revertPayment(BigDecimal applied) {
        InstallmentAllocator.revert(schedule, applied);
        totalPaid = totalPaid.subtract(applied);
        outstandingBalance = outstandingBalance.add(applied);
        if ("PAID".equals(status) && outstandingBalance.signum() > 0) {
            status = "ACTIVE";
        }
        refreshNextPaymentDate();
    }

    public void refreshNextPaymentDate() {
        nextPaymentDate = InstallmentAllocator.nextDueDate(schedule).orElse(null);
    }

    // ==================== Calculated Business Methods ====================

    /** Monto de cada cuota, redondeado hacia abajo; la última absorbe los centavos restantes. */
    public BigDecimal getInstallmentAmount() {
        return getTotalPayableAmount()
                .divide(BigDecimal.valueOf(numberOfInstallments), 2, java.math.RoundingMode.DOWN);
    }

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
