package com.afico.application.port.out;

import com.afico.domain.model.Payment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Output Port: Save Payment
 * RF-06: GPS audit trail support
 */
public interface SavePaymentPort {

    Payment savePayment(Payment payment);

    List<Payment> findByLoanId(Long loanId);

    Optional<Payment> findById(Long id);

    /** Busca por el UUID de la operación (cobro offline o pago de pasarela) para no duplicarla. */
    Optional<Payment> findByAppTransactionId(UUID appTransactionId);
}
