package com.afico.application.port.in;

import com.afico.application.dto.CollectorPayment;
import com.afico.application.dto.GatewayPayment;
import com.afico.application.dto.PayoffCommand;
import com.afico.application.dto.PaymentReceipt;

/**
 * Puerto de entrada: único camino para que un pago modifique un préstamo.
 * Todas las APIs (app del cobrador, API de préstamos y webhook de la pasarela) pasan por aquí.
 */
public interface ProcessPaymentUseCase {

    PaymentReceipt registerCollectorPayment(CollectorPayment command);

    /**
     * Liquida hoy un préstamo de cuota fija sobre saldos, sin cobrar el interés que todavía no se genera.
     * El pago del recibo es null si el saldo a favor alcanzó y no entró dinero.
     */
    PaymentReceipt payOff(PayoffCommand command);

    /**
     * Lleva el sistema al estado que reporta la pasarela. Se puede llamar cualquier número de veces
     * con la misma notificación.
     */
    PaymentReceipt syncGatewayPayment(GatewayPayment payment);
}
