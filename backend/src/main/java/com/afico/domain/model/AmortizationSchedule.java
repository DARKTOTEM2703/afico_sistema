package com.afico.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * AmortizationSchedule Domain Model - Pure domain entity (No Spring annotations)
 * Represents a single installment in a loan's amortization schedule.
 *
 * RN-01: Sunday Exclusion - Schedule generation must skip Sundays for DAILY frequency.
 */
public class AmortizationSchedule {

    private Long id;
    private Long loanId;
    private int installmentNumber;
    private LocalDate dueDate;
    private BigDecimal principalAmount;
    private BigDecimal interestAmount;
    private BigDecimal totalAmount;
    private BigDecimal interestNotCharged = BigDecimal.ZERO; // pactado que no se cobra por liquidar antes
    private BigDecimal paidAmount;
    private String status; // PENDING, PARTIAL, PAID (la mora se deriva de dueDate)
    private LocalDate paymentDate;
    private boolean breakdownMissing; // la base no separa capital e interés: no se puede calcular mora

    // Constructors
    public AmortizationSchedule() {
    }

    public AmortizationSchedule(Long loanId, int installmentNumber, LocalDate dueDate,
                                BigDecimal principalAmount, BigDecimal interestAmount) {
        this.loanId = loanId;
        this.installmentNumber = installmentNumber;
        this.dueDate = dueDate;
        this.principalAmount = principalAmount;
        this.interestAmount = interestAmount;
        this.totalAmount = principalAmount.add(interestAmount);
        this.paidAmount = BigDecimal.ZERO;
        this.status = "PENDING";
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getLoanId() {
        return loanId;
    }

    public void setLoanId(Long loanId) {
        this.loanId = loanId;
    }

    public int getInstallmentNumber() {
        return installmentNumber;
    }

    public void setInstallmentNumber(int installmentNumber) {
        this.installmentNumber = installmentNumber;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public BigDecimal getPrincipalAmount() {
        return principalAmount;
    }

    public void setPrincipalAmount(BigDecimal principalAmount) {
        this.principalAmount = principalAmount;
    }

    /** Interés que se cobra: el pactado menos el que se dejó de cobrar por liquidar antes. */
    public BigDecimal getInterestAmount() {
        return interestNotCharged.signum() == 0 ? interestAmount : interestAmount.subtract(interestNotCharged);
    }

    public BigDecimal getScheduledInterest() {
        return interestAmount;
    }

    public BigDecimal getInterestNotCharged() {
        return interestNotCharged;
    }

    public void setInterestNotCharged(BigDecimal interestNotCharged) {
        this.interestNotCharged = interestNotCharged;
    }

    public void setInterestAmount(BigDecimal interestAmount) {
        this.interestAmount = interestAmount;
    }

    /** Lo que hay que cubrir de la cuota. */
    public BigDecimal getTotalAmount() {
        return interestNotCharged.signum() == 0 ? totalAmount : totalAmount.subtract(interestNotCharged);
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        this.paidAmount = paidAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDate paymentDate) {
        this.paymentDate = paymentDate;
    }

    public boolean isBreakdownMissing() {
        return breakdownMissing;
    }

    public void setBreakdownMissing(boolean breakdownMissing) {
        this.breakdownMissing = breakdownMissing;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AmortizationSchedule that = (AmortizationSchedule) o;
        return Objects.equals(id, that.id) && Objects.equals(loanId, that.loanId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, loanId);
    }

    @Override
    public String toString() {
        return "AmortizationSchedule{" +
                "id=" + id +
                ", loanId=" + loanId +
                ", installmentNumber=" + installmentNumber +
                ", dueDate=" + dueDate +
                ", totalAmount=" + totalAmount +
                ", status='" + status + '\'' +
                '}';
    }
}
