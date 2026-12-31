package com.afico.domain.model;

import com.afico.domain.service.Amortization;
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
    private BigDecimal interestRate; // AMORTIZED: % anual. FLAT: % fijo sobre el capital por todo el plazo
    private Amortization.Method interestMethod = Amortization.Method.FLAT;
    private Integer termMonths; // plazo capturado; null si el préstamo se definió por número de cuotas
    private LocalDate grantedOn; // fecha de negocio en que se otorgó
    private LocalDate dueDate; // vencimiento final guardado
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
    private BigDecimal advanceAmount = BigDecimal.ZERO.setScale(2); // saldo a favor, todavía sin aplicar
    private BigDecimal interestNotCharged = BigDecimal.ZERO.setScale(2); // no se cobra por liquidar antes

    // Constructors
    public Loan() {
    }

    public Loan(Long clientId, BigDecimal principalAmount, BigDecimal interestRate,
                String frequency, int numberOfInstallments, LocalDate startDate) {
        this(clientId, principalAmount, interestRate, frequency, numberOfInstallments, startDate,
                Amortization.Method.FLAT);
    }

    public Loan(Long clientId, BigDecimal principalAmount, BigDecimal interestRate,
                String frequency, int numberOfInstallments, LocalDate startDate,
                Amortization.Method interestMethod) {
        this.interestMethod = interestMethod;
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

    /** Suma (o resta, si es negativo) dinero que cuenta contra el saldo. Solo lo usa LoanLedger. */
    public void credit(BigDecimal amount) {
        totalPaid = totalPaid.add(amount);
        outstandingBalance = outstandingBalance.subtract(amount);
    }

    public BigDecimal getInterestNotCharged() {
        return interestNotCharged;
    }

    public void setInterestNotCharged(BigDecimal interestNotCharged) {
        this.interestNotCharged = interestNotCharged;
    }

    /** Deja de cobrar interés todavía no generado (negativo: vuelve a cobrarlo). Lo pactado no cambia. */
    public void forgoInterest(BigDecimal amount) {
        interestNotCharged = interestNotCharged.add(amount);
        outstandingBalance = outstandingBalance.subtract(amount);
    }

    public BigDecimal getAdvanceAmount() {
        return advanceAmount;
    }

    public void setAdvanceAmount(BigDecimal advanceAmount) {
        this.advanceAmount = advanceAmount;
    }

    public void refreshNextPaymentDate() {
        nextPaymentDate = InstallmentAllocator.nextDueDate(schedule).orElse(null);
    }

    // ==================== Calculated Business Methods ====================

    /** Cuota regular; la última puede variar por centavos. */
    public BigDecimal getInstallmentAmount() {
        return shares().get(0).total();
    }

    /** Capital más todo el interés ordinario programado. */
    public BigDecimal getTotalPayableAmount() {
        return principalAmount.add(getTotalInterest());
    }

    public BigDecimal getTotalInterest() {
        return shares().stream().map(Amortization.Share::interest).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Amortization.Share> shares() {
        return Amortization.schedule(interestMethod, principalAmount, interestRate, frequency, numberOfInstallments);
    }

    public Amortization.Method getInterestMethod() {
        return interestMethod;
    }

    public void setInterestMethod(Amortization.Method interestMethod) {
        this.interestMethod = interestMethod;
    }

    public Integer getTermMonths() {
        return termMonths;
    }

    public void setTermMonths(Integer termMonths) {
        this.termMonths = termMonths;
    }

    public LocalDate getGrantedOn() {
        return grantedOn;
    }

    public void setGrantedOn(LocalDate grantedOn) {
        this.grantedOn = grantedOn;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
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
