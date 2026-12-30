package com.afico.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Un renglón del historial de dinero de un préstamo. Solo se agregan: corregir es agregar otro renglón. */
public record Movement(Long id, Long loanId, Long paymentId, Long adjustmentId, Kind kind, Concept concept,
                       Allocation allocation, Integer installment, BigDecimal amount, LocalDate date, UUID actor) {

    public enum Kind { OPENING, RECEIPT, APPLICATION, REVERSAL, REFUND, WAIVER }

    /** BALANCE: abono al saldo sin desglose (préstamo sin calendario de cuotas). */
    public enum Concept { INTEREST, MORATORY, PRINCIPAL, BALANCE }

    /** Las tres clases de aplicación: lo ya exigible, lo adelantado y lo anticipado (liquidación). */
    public enum Allocation { DUE, ADVANCE, PREPAYMENT }
}
