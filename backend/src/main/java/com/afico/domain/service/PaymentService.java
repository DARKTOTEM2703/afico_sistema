package com.afico.domain.service;

import com.afico.domain.model.Payment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PaymentService - Domain Service for payment processing logic
 * Pure domain logic with no Spring annotations.
 *
 * RF-06: Audit - Ensures GPS coordinates are captured with payments.
 */
@Service
@Slf4j
public class PaymentService {

    /**
     * Validates a payment transaction
     * RF-06: Ensures GPS coordinates are present for audit trail
     *
     * @param payment The payment to validate
     * @return true if payment is valid, false otherwise
     */
    public boolean validatePayment(Payment payment) {
        log.debug("Validating payment: {}", payment.getId());
        
        // Validate payment amount (must be positive)
        if (payment.getAmount() == null || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Payment validation failed: Invalid amount {}", payment.getAmount());
            return false;
        }
        
        // Validate payment date (not in future, within reasonable grace period)
        if (payment.getPaymentDate() == null) {
            log.warn("Payment validation failed: Missing payment date");
            return false;
        }
        
        LocalDate paymentDate = payment.getPaymentDate().toLocalDate();
        LocalDate today = LocalDate.now();
        
        // Payment cannot be in the future
        if (paymentDate.isAfter(today)) {
            log.warn("Payment validation failed: Future date {}", paymentDate);
            return false;
        }
        
        // Payment cannot be too old (e.g., more than 90 days in the past)
        LocalDate gracePeriodLimit = today.minusDays(90);
        if (paymentDate.isBefore(gracePeriodLimit)) {
            log.warn("Payment validation failed: Date too old {} (limit: {})", paymentDate, gracePeriodLimit);
            return false;
        }
        
        // RF-06: Verify GPS coordinates are present for audit
        if (payment.getGpsLat() == null || payment.getGpsLng() == null) {
            log.warn("Payment validation failed: Missing GPS coordinates");
            return false;
        }
        
        // Validate GPS coordinate ranges
        if (payment.getGpsLat() < -90.0 || payment.getGpsLat() > 90.0 ||
            payment.getGpsLng() < -180.0 || payment.getGpsLng() > 180.0) {
            log.warn("Payment validation failed: Invalid GPS coordinates lat={}, lng={}", 
                payment.getGpsLat(), payment.getGpsLng());
            return false;
        }
        
        log.debug("Payment validation successful");
        return true;
    }

    /**
     * Applies payment to a loan installment
     * RF-06: GPS data is preserved in audit log
     *
     * @param payment The payment to apply
     * @param installmentTotal The total amount due for the installment
     * @return PaymentResult with status and details
     */
    public PaymentResult applyPayment(Payment payment, BigDecimal installmentTotal) {
        log.info("Applying payment {} of amount {} to installment total {}", 
            payment.getId(), payment.getAmount(), installmentTotal);
        
        PaymentResult result = new PaymentResult();
        
        // Check if payment amount matches or exceeds installment
        int comparison = payment.getAmount().compareTo(installmentTotal);
        
        if (comparison >= 0) {
            // Full payment or overpayment
            result.setFullPayment(true);
            result.setRemainingBalance(BigDecimal.ZERO);
            
            if (comparison > 0) {
                // Overpayment - apply excess to next installment
                BigDecimal overpayment = payment.getAmount().subtract(installmentTotal);
                result.setOverpayment(overpayment);
                log.info("Overpayment detected: {}", overpayment);
            }
        } else {
            // Partial payment
            result.setFullPayment(false);
            BigDecimal shortfall = installmentTotal.subtract(payment.getAmount());
            result.setRemainingBalance(shortfall);
            result.setPartialPayment(true);
            log.warn("Partial payment: {} short of full amount", shortfall);
        }
        
        // RF-06: GPS coordinates are already captured in Payment entity
        log.debug("Payment GPS coordinates: lat={}, lng={}", payment.getGpsLat(), payment.getGpsLng());
        result.setSuccess(true);
        
        return result;
    }

    /**
     * Processes refund for a payment
     * RF-06: Audit trail includes GPS data of refund transaction
     *
     * @param originalPayment The payment to refund
     * @param refundReason The reason for refund
     * @param currentGpsLat Current GPS latitude for audit
     * @param currentGpsLng Current GPS longitude for audit
     * @return A new Payment representing the refund
     */
    public Payment refundPayment(Payment originalPayment, String refundReason, 
                                 Double currentGpsLat, Double currentGpsLng) {
        log.info("Processing refund for payment {} - Reason: {}", originalPayment.getId(), refundReason);
        
        // Validate refund eligibility
        if (originalPayment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            log.error("Cannot refund payment with non-positive amount");
            throw new IllegalArgumentException("Cannot refund payment with amount <= 0");
        }
        
        // Create reverse payment entry (negative amount)
        Payment refund = new Payment();
        refund.setAmount(originalPayment.getAmount().negate());
        refund.setPaymentDate(LocalDateTime.now());
        refund.setPaymentMethod(originalPayment.getPaymentMethod());
        refund.setDescription("REFUND: " + refundReason);
        
        // RF-06: Log refund with GPS coordinates
        refund.setGpsLat(currentGpsLat);
        refund.setGpsLng(currentGpsLng);
        
        log.info("Refund created: {} at GPS [{}, {}]", refund.getAmount(), currentGpsLat, currentGpsLng);
        return refund;
    }

    /**
     * Detects overdue payments
     *
     * @param paymentAmount The amount paid
     * @param dueAmount The amount due
     * @return true if payment is overdue by calculation, false otherwise
     */
    public boolean isOverduePayment(BigDecimal paymentAmount, BigDecimal dueAmount) {
        return paymentAmount.compareTo(dueAmount) < 0;
    }
    
    /**
     * Result object for payment application
     */
    public static class PaymentResult {
        private boolean success;
        private boolean fullPayment;
        private boolean partialPayment;
        private BigDecimal remainingBalance;
        private BigDecimal overpayment;
        
        public PaymentResult() {
            this.remainingBalance = BigDecimal.ZERO;
            this.overpayment = BigDecimal.ZERO;
        }
        
        // Getters and setters
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        
        public boolean isFullPayment() { return fullPayment; }
        public void setFullPayment(boolean fullPayment) { this.fullPayment = fullPayment; }
        
        public boolean isPartialPayment() { return partialPayment; }
        public void setPartialPayment(boolean partialPayment) { this.partialPayment = partialPayment; }
        
        public BigDecimal getRemainingBalance() { return remainingBalance; }
        public void setRemainingBalance(BigDecimal remainingBalance) { this.remainingBalance = remainingBalance; }
        
        public BigDecimal getOverpayment() { return overpayment; }
        public void setOverpayment(BigDecimal overpayment) { this.overpayment = overpayment; }
    }
}
