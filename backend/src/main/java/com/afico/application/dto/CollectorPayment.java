package com.afico.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Cobro registrado por personal de la empresa.
 *
 * @param registeredBy     usuario autenticado que registra el cobro
 * @param onlyOwnPortfolio true si solo puede cobrar préstamos que tiene asignados (rol COBRADOR)
 * @param transactionId    UUID generado por la app; reenviarlo no duplica el cobro
 * @param latitude         posición del dispositivo al cobrar (RF-06), opcional
 * @param qrCode           contenido escaneado del QR del cliente, opcional
 */
public record CollectorPayment(
        Long loanId,
        BigDecimal amount,
        String method,
        UUID registeredBy,
        boolean onlyOwnPortfolio,
        UUID transactionId,
        Double latitude,
        Double longitude,
        String qrCode,
        String notes) {
}
