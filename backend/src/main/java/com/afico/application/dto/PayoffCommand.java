package com.afico.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Liquidación anticipada registrada por la oficina.
 *
 * @param amount        saldo para liquidar que se le mostró a quien confirma; si cambió, se rechaza
 * @param transactionId reenviarlo no duplica el cobro
 */
public record PayoffCommand(Long loanId, BigDecimal amount, String method, UUID registeredBy, UUID transactionId,
                            String notes) {
}
