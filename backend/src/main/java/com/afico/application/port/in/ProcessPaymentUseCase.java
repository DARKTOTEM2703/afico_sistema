package com.afico.application.port.in;

import com.afico.application.dto.request.ProcessPaymentRequest;
import com.afico.domain.model.Payment;


/**
 * ProcessPaymentUseCase - Input Port
 * Defines the contract for processing loan payments.
 * RF-06: GPS tracking for audit trail.
 */
public interface ProcessPaymentUseCase {

    /**
     * @param collectorId id del cobrador autenticado que registra el pago (trazabilidad)
     */
    Payment processPayment(Long loanId, ProcessPaymentRequest request, java.util.UUID collectorId);
}
