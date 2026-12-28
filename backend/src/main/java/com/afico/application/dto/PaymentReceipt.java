package com.afico.application.dto;

import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;

/**
 * @param duplicate true si la operación ya estaba registrada y no se volvió a aplicar
 */
public record PaymentReceipt(Payment payment, Loan loan, boolean duplicate) {
}
