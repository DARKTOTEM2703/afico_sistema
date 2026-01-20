package com.afico.application.port.in;

import com.afico.domain.model.Payment;
import java.math.BigDecimal;

/**
 * ProcessPaymentUseCase - Input Port
 * Defines the contract for processing loan payments.
 * Hexagonal Architecture: Application layer depends on this interface.
 */
public interface ProcessPaymentUseCase {

    /**
     * Processes a payment for a loan
     *
     * @param loanId The ID of the loan
     * @param amount The payment amount
     * @param paymentMethod The payment method (TRANSFER, CHECK, CASH, etc.)
     * @param gpsLat GPS latitude for audit trail (RF-06)
     * @param gpsLng GPS longitude for audit trail (RF-06)
     * @return The processed Payment
     */
    Payment processPayment(Long loanId, BigDecimal amount, String paymentMethod,
                          Double gpsLat, Double gpsLng);
}
