package com.afico.application.dto;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.service.Amortization;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Condiciones con las que se calcula un préstamo. Única lectura de "plazo en meses" contra "número de cuotas"
 * y del método por omisión, para que la vista previa, el alta y el comparador no difieran.
 */
public record LoanConditions(BigDecimal principal, BigDecimal interestRate, String frequency,
                             Amortization.Method method, int installments, Integer termMonths) {

    /**
     * @param method null usa cuota fija sobre saldos (tasa anual)
     * @param installments null si se captura el plazo en meses
     */
    public static LoanConditions of(BigDecimal principal, BigDecimal interestRate, String frequency, String method,
                                    Integer installments, Integer termMonths) {
        Amortization.Method chosen = method == null ? Amortization.Method.AMORTIZED : Amortization.Method.valueOf(method);
        if (installments == null && termMonths == null) {
            throw new BusinessRuleException("Indique el plazo en meses o el número de cuotas");
        }
        int count = installments != null ? installments : Amortization.installmentsFor(frequency, termMonths);
        if (installments != null && termMonths != null
                && installments != Amortization.installmentsFor(frequency, termMonths)) {
            throw new BusinessRuleException("El número de cuotas no corresponde al plazo en meses");
        }
        if (count < 1 || count > Amortization.MAX_INSTALLMENTS) {
            throw new BusinessRuleException("El plazo da " + count + " cuotas; el máximo es "
                    + Amortization.MAX_INSTALLMENTS + ". Reduzca el plazo o cambie la frecuencia.");
        }
        requireAmortizing(chosen, principal, interestRate, frequency, count);
        return new LoanConditions(principal, interestRate, frequency, chosen, count, termMonths);
    }

    /**
     * En cuota fija sobre saldos cada cuota debe abonar a capital; si no, todo se cobra de golpe al final.
     * Solo se revisa al cotizar u otorgar: los préstamos que ya existen se siguen calculando igual.
     */
    private static void requireAmortizing(Amortization.Method method, BigDecimal principal, BigDecimal rate,
                                          String frequency, int count) {
        if (method == Amortization.Method.AMORTIZED && count > 1
                && Amortization.schedule(method, principal, rate, frequency, count).get(0).principal().signum() == 0) {
            throw new BusinessRuleException("Con ese capital, tasa y plazo las cuotas no abonan a capital. "
                    + "Reduzca el plazo.");
        }
    }

    /**
     * Fecha del primer pago. Sobre saldos es, por omisión, un periodo después de la fecha de negocio y nunca el
     * mismo día: cada pago cobra un periodo completo de interés. En cargo fijo es, por omisión, ese mismo día.
     *
     * @param requested null para usar la fecha por omisión
     * @param maxDays días máximos entre hoy (fecha de negocio) y el primer pago capturado
     */
    public LocalDate firstPayment(LocalDate requested, LocalDate today, int maxDays) {
        boolean amortized = method == Amortization.Method.AMORTIZED;
        if (requested == null) {
            return amortized ? Amortization.periodAfter(today, frequency) : today;
        }
        if (requested.isAfter(today.plusDays(maxDays))) {
            throw new BusinessRuleException("La fecha del primer pago no puede pasar de " + maxDays
                    + " días: elija a más tardar el " + today.plusDays(maxDays));
        }
        if (amortized && !requested.isAfter(today)) {
            throw new BusinessRuleException("En cuota fija sobre saldos la fecha del primer pago debe ser posterior al "
                    + today + ": cada pago cobra el interés de un periodo completo");
        }
        return requested;
    }
}
