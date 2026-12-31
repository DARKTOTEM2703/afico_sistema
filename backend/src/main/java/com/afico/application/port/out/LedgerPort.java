package com.afico.application.port.out;

import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.MoratoryTimeline;
import com.afico.domain.model.Movement;
import com.afico.domain.service.LoanLedger;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Historial de movimientos y condiciones de mora. Todo se agrega; nada se actualiza ni se borra. */
public interface LedgerPort {

    /** Movimientos en el orden en que se registraron. */
    List<Movement> movements(Long loanId);

    Map<Long, List<Movement>> movements(Collection<Long> loanIds);

    void append(List<Movement> movements);

    /** Todas las condiciones registradas, con su fecha efectiva; vacía si no hay. */
    MoratoryTimeline terms(Long loanId);

    Map<Long, MoratoryTimeline> terms(Collection<Long> loanIds);

    /** Agrega una fila de condiciones y devuelve su id. */
    long saveTerms(Long loanId, MoratoryTerms terms, UUID actor);

    void saveCharges(Long loanId, List<LoanLedger.Charge> charges);

    /** Liquidación o refinanciamiento de un préstamo, con cómo se calculó. */
    record Settlement(String kind, LocalDate settledOn, Long paymentId, Long newLoanId,
                      java.math.BigDecimal principal, java.math.BigDecimal interestOverdue,
                      java.math.BigDecimal interestCurrent, java.math.BigDecimal moratory,
                      java.math.BigDecimal creditUsed, java.math.BigDecimal amount,
                      java.math.BigDecimal interestNotCharged, java.time.LocalDateTime voidedAt) {

        public static Settlement of(String kind, LoanLedger.Payoff payoff, Long paymentId, Long newLoanId) {
            return new Settlement(kind, payoff.asOf(), paymentId, newLoanId, payoff.principal(),
                    payoff.interestOverdue(), payoff.interestCurrent(), payoff.moratory(), payoff.creditUsed(),
                    payoff.amount(), payoff.interestNotCharged(), null);
        }
    }

    void saveSettlement(Long loanId, Settlement settlement, UUID actor);

    /** En el orden en que se registraron, incluidas las anuladas. */
    List<Settlement> settlements(Long loanId);

    /** Marca como anuladas las liquidaciones vigentes: una devolución volvió a cobrar su interés. */
    void voidSettlements(Long loanId, UUID actor);

    /** Un tramo del cálculo de mora que se le cobró a un pago, con las condiciones usadas. */
    record ChargeLine(int installment, LocalDate from, LocalDate to, int days, java.math.BigDecimal principal,
                      java.math.BigDecimal amount, java.math.BigDecimal installmentTotal, java.math.BigDecimal charged,
                      java.math.BigDecimal rate, String ratePeriod, Integer dayBasis, String rounding) {
    }

    List<ChargeLine> charges(Long paymentId);

    /** Préstamos con saldo a favor y una cuota que vence a más tardar en la fecha dada. */
    List<Long> loansWithDueAdvance(LocalDate upTo);

    /** Préstamos con saldo a favor aplicado con fecha posterior a la indicada. */
    List<Long> loansWithAdvanceAfter(LocalDate date);
}
