package com.afico.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Solicitud de devolver dinero (parte de un pago o saldo a favor) o de condonar interés moratorio. La pide una persona, la autoriza
 * otra y solo al registrar el comprobante (conciliación) se mueve el historial.
 */
public record LoanAdjustment(Long id, Long loanId, Long paymentId, Type type, BigDecimal amount, String reason,
                             Status status, UUID requestedBy, LocalDateTime requestedAt, UUID authorizedBy,
                             LocalDateTime authorizedAt, UUID executedBy, LocalDateTime executedAt,
                             String reference, String closingNote) {

    public enum Type { PAYMENT_REFUND, ADVANCE_RETURN, MORATORY_WAIVER }

    public enum Status { REQUESTED, AUTHORIZED, EXECUTED, REJECTED }

    public boolean open() {
        return status == Status.REQUESTED || status == Status.AUTHORIZED;
    }

    public static LoanAdjustment request(Long loanId, Long paymentId, Type type, BigDecimal amount, String reason,
                                         UUID requestedBy, LocalDateTime now) {
        return new LoanAdjustment(null, loanId, paymentId, type, amount, reason, Status.REQUESTED, requestedBy, now,
                null, null, null, null, null, null);
    }

    public LoanAdjustment authorized(UUID by, LocalDateTime now) {
        return new LoanAdjustment(id, loanId, paymentId, type, amount, reason, Status.AUTHORIZED, requestedBy,
                requestedAt, by, now, null, null, null, null);
    }

    public LoanAdjustment rejected(String note) {
        return new LoanAdjustment(id, loanId, paymentId, type, amount, reason, Status.REJECTED, requestedBy,
                requestedAt, authorizedBy, authorizedAt, null, null, null, note);
    }

    public LoanAdjustment executed(UUID by, LocalDateTime now, String receipt) {
        return new LoanAdjustment(id, loanId, paymentId, type, amount, reason, Status.EXECUTED, requestedBy,
                requestedAt, authorizedBy, authorizedAt, by, now, receipt, closingNote);
    }
}
