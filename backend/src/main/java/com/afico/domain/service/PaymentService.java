package com.afico.domain.service;

import com.afico.domain.model.Payment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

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
        // TODO: Validate payment amount (must be positive and within loan terms)
        // TODO: Validate payment date (not in future, within reasonable grace period)
        // TODO: RF-06: Verify GPS coordinates are present
        if (payment.getGpsLat() == null || payment.getGpsLng() == null) {
            return false; // GPS coordinates required for audit
        }
        return payment.getAmount().compareTo(BigDecimal.ZERO) > 0;
    }

    /**
     * Applies payment to a loan installment
     * RF-06: GPS data is preserved in audit log
     *
     * @param payment The payment to apply
     * @param installmentTotal The total amount due for the installment
     * @return true if payment is successfully applied, false otherwise
     */
    public boolean applyPayment(Payment payment, BigDecimal installmentTotal) {
        // TODO: Check if payment amount matches or exceeds installment
        // TODO: RF-06: Create audit entry with GPS coordinates
        // TODO: Handle partial payments
        // TODO: Calculate and track overpayments or shortfalls
        return true; // Placeholder
    }

    /**
     * Processes refund for a payment
     * RF-06: Audit trail includes GPS data of refund transaction
     *
     * @param originalPayment The payment to refund
     * @param refundReason The reason for refund
     * @return A new Payment representing the refund
     */
    public Payment refundPayment(Payment originalPayment, String refundReason) {
        // TODO: Validate refund eligibility
        // TODO: Create reverse payment entry
        // TODO: RF-06: Log refund with GPS coordinates
        return null; // Placeholder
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
}
