package com.afico.infrastructure.adapter.in.web;

import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * LoanController - REST Adapter (Input)
 * Hexagonal Architecture: Adapter that exposes loan operations via REST API.
 */
@RestController
@RequestMapping("/api/v1/loans")
@CrossOrigin(origins = "*", maxAge = 3600)
public class LoanController {

    @Autowired
    private CreateLoanUseCase createLoanUseCase;

    @Autowired
    private ProcessPaymentUseCase processPaymentUseCase;

    @Autowired
    private RefinanceLoanUseCase refinanceLoanUseCase;

    /**
     * Creates a new loan
     *
     * @param request CreateLoanRequest containing loan details
     * @return ResponseEntity containing the created Loan
     */
    @PostMapping
    public ResponseEntity<Loan> createLoan(@RequestBody CreateLoanRequest request) {
        // TODO: Validate request fields
        // TODO: Call CreateLoanUseCase.createLoan()
        // TODO: Return 201 Created with Location header

        Loan loan = createLoanUseCase.createLoan(
                request.getClientId(),
                request.getPrincipalAmount(),
                request.getInterestRate(),
                request.getFrequency(),
                request.getNumberOfInstallments(),
                request.getStartDate()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(loan);
    }

    /**
     * Retrieves a loan by ID
     *
     * @param loanId The ID of the loan
     * @return ResponseEntity containing the Loan
     */
    @GetMapping("/{loanId}")
    public ResponseEntity<Loan> getLoan(@PathVariable Long loanId) {
        // TODO: Call repository to load loan
        // TODO: Return 200 OK if found, 404 Not Found otherwise
        return ResponseEntity.ok(new Loan());
    }

    /**
     * Processes a payment for a loan
     *
     * @param loanId The ID of the loan
     * @param request ProcessPaymentRequest containing payment details
     * @return ResponseEntity containing the processed Payment
     */
    @PostMapping("/{loanId}/payments")
    public ResponseEntity<Payment> processPayment(@PathVariable Long loanId,
                                                   @RequestBody ProcessPaymentRequest request) {
        // TODO: Validate request fields
        // TODO: Call ProcessPaymentUseCase.processPayment()
        // TODO: Handle errors (invalid loan, payment exceeds due amount, etc.)

        Payment payment = processPaymentUseCase.processPayment(
                loanId,
                request.getAmount(),
                request.getPaymentMethod(),
                request.getGpsLat(),
                request.getGpsLng()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(payment);
    }

    /**
     * Refinances an existing loan
     *
     * @param loanId The ID of the loan to refinance
     * @return ResponseEntity containing the new refined Loan
     */
    @PostMapping("/{loanId}/refinance")
    public ResponseEntity<Loan> refinanceLoan(@PathVariable Long loanId) {
        // TODO: Validate loan is eligible for refinancing
        // TODO: Call RefinanceLoanUseCase.refinanceLoan()

        Loan refinancedLoan = refinanceLoanUseCase.refinanceLoan(loanId);

        return ResponseEntity.status(HttpStatus.CREATED).body(refinancedLoan);
    }

    // ==================== DTOs ====================

    public static class CreateLoanRequest {
        private Long clientId;
        private BigDecimal principalAmount;
        private BigDecimal interestRate;
        private String frequency;
        private Integer numberOfInstallments;
        private LocalDate startDate;

        // Getters and Setters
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

        public Integer getNumberOfInstallments() {
            return numberOfInstallments;
        }

        public void setNumberOfInstallments(Integer numberOfInstallments) {
            this.numberOfInstallments = numberOfInstallments;
        }

        public LocalDate getStartDate() {
            return startDate;
        }

        public void setStartDate(LocalDate startDate) {
            this.startDate = startDate;
        }
    }

    public static class ProcessPaymentRequest {
        private BigDecimal amount;
        private String paymentMethod;
        private Double gpsLat;
        private Double gpsLng;

        // Getters and Setters
        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }

        public String getPaymentMethod() {
            return paymentMethod;
        }

        public void setPaymentMethod(String paymentMethod) {
            this.paymentMethod = paymentMethod;
        }

        public Double getGpsLat() {
            return gpsLat;
        }

        public void setGpsLat(Double gpsLat) {
            this.gpsLat = gpsLat;
        }

        public Double getGpsLng() {
            return gpsLng;
        }

        public void setGpsLng(Double gpsLng) {
            this.gpsLng = gpsLng;
        }
    }
}
