package com.afico.application.dto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Máximo de días entre el alta de un préstamo y su primer pago. No afecta préstamos ya otorgados. */
@Component
public record FirstPaymentLimit(@Value("${afico.loans.max-days-to-first-payment}") int days) {

    public FirstPaymentLimit {
        // La fecha por omisión mensual cae hasta 32 días después (31 y, si es domingo, el lunes)
        if (days < 32) {
            throw new IllegalStateException("afico.loans.max-days-to-first-payment debe ser de 32 días o más");
        }
    }
}
