package com.afico.application.port.in;

import com.afico.application.dto.request.ProcessPaymentRequest;
import com.afico.domain.model.Payment;

import java.util.UUID;

/**
 * ProcessPaymentUseCase - Input Port
 * Defines the contract for processing loan payments.
 * RF-06: GPS tracking for audit trail.
 */
public interface ProcessPaymentUseCase {

    Payment processPayment(UUID loanId, ProcessPaymentRequest request);
}
