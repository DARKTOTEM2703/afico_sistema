package com.afico.application.port.out;

import com.afico.domain.model.MoratoryTerms;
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

    /** Las vigentes, o {@link MoratoryTerms#NONE}. */
    MoratoryTerms terms(Long loanId);

    Map<Long, MoratoryTerms> terms(Collection<Long> loanIds);

    void saveTerms(Long loanId, MoratoryTerms terms, UUID actor);

    void saveCharges(Long loanId, Long termsId, List<LoanLedger.Charge> charges);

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
