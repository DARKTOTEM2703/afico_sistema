package com.afico.application.usecase;

import com.afico.application.dto.CollectorPayment;
import com.afico.application.dto.GatewayPayment;
import com.afico.application.dto.PayoffCommand;
import com.afico.application.dto.PaymentReceipt;
import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.out.LedgerPort;
import com.afico.application.port.out.LoadClientPort;
import com.afico.application.port.out.SavePaymentPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.ForbiddenOperationException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Client;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import com.afico.domain.service.GeoDistance;
import com.afico.domain.service.LoanLedger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Registro de pagos. El préstamo se bloquea antes de leer o decidir nada, así que dos cobros
 * simultáneos se aplican uno tras otro y un reenvío siempre encuentra el pago original.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ProcessPaymentUseCaseImpl implements ProcessPaymentUseCase {

    /** RF-06: distancia máxima entre cobrador y domicilio para dar por validada la visita. */
    private static final double MAX_DISTANCE_METERS = 100;

    private final SavePaymentPort savePaymentPort;
    private final LoadClientPort loadClientPort;
    private final LoanAccounts accounts;
    private final AdjustmentService adjustments;
    private final BusinessCalendar calendar;
    private final LedgerPort ledgers;

    @Override
    public PaymentReceipt registerCollectorPayment(CollectorPayment command) {
        BigDecimal amount = validAmount(command.amount());
        LoanLedger ledger = accounts.lock(command.loanId(), command.registeredBy());
        Loan loan = ledger.loan();
        if (command.onlyOwnPortfolio() && !command.registeredBy().equals(loan.getCollectorId())) {
            throw new ForbiddenOperationException("Este préstamo no está asignado a usted");
        }

        UUID transactionId = command.transactionId() != null ? command.transactionId() : UUID.randomUUID();
        var existing = savePaymentPort.findByAppTransactionId(transactionId);
        if (existing.isPresent()) {
            return resend(existing.get(), loan, amount);
        }

        if (!loan.acceptsPayments()) {
            throw new BusinessRuleException("El préstamo no admite pagos (estado " + loan.getStatus() + ")");
        }
        LocalDate today = accounts.today();
        ledger.applyDueAdvance(today);
        BigDecimal due = ledger.totalDue(today);
        if (amount.compareTo(due) > 0) {
            throw new BusinessRuleException("El monto excede el saldo pendiente de $" + due);
        }

        Payment payment = new Payment(loan.getId(), amount, calendar.now(), command.method(),
                command.latitude(), command.longitude());
        payment.setSource(Payment.SOURCE_COLLECTOR);
        payment.setCollectorId(command.registeredBy());
        payment.setAppTransactionId(transactionId);
        payment.setDescription(command.notes());
        payment.setStatus(Payment.STATUS_COMPLETED);
        verifyVisit(payment, command, loan.getClientId());

        return settle(payment, ledger, amount, today);
    }

    @Override
    public PaymentReceipt payOff(PayoffCommand command) {
        BigDecimal amount = command.amount().signum() == 0 ? BigDecimal.ZERO.setScale(2) : validAmount(command.amount());
        LoanLedger ledger = accounts.lock(command.loanId(), command.registeredBy());
        Loan loan = ledger.loan();
        UUID transactionId = command.transactionId() != null ? command.transactionId() : UUID.randomUUID();
        var existing = savePaymentPort.findByAppTransactionId(transactionId);
        if (existing.isPresent()) {
            return resend(existing.get(), loan, amount);
        }
        accounts.requireNoOpenRefunds(loan.getId());

        Payment payment = null;
        if (amount.signum() > 0) {
            payment = new Payment(loan.getId(), amount, calendar.now(), command.method(), null, null);
            payment.setSource(Payment.SOURCE_COLLECTOR);
            payment.setCollectorId(command.registeredBy());
            payment.setAppTransactionId(transactionId);
            payment.setDescription(command.notes() == null ? "Liquidación anticipada" : command.notes());
            payment.setStatus(Payment.STATUS_COMPLETED);
            payment.setAppliedAmount(amount);
            payment = savePaymentPort.savePayment(payment);
        }
        Long paymentId = payment == null ? null : payment.getId();
        LoanLedger.Payoff payoff = ledger.payOff(paymentId, amount, accounts.today());
        accounts.save(ledger);
        ledgers.saveSettlement(loan.getId(), LedgerPort.Settlement.of("PAYOFF", payoff, paymentId, null),
                command.registeredBy());
        log.info("Préstamo liquidado: préstamo={} importe={} interés no cobrado={}", loan.getId(), amount,
                payoff.interestNotCharged());
        return new PaymentReceipt(payment, loan, false);
    }

    @Override
    public PaymentReceipt syncGatewayPayment(GatewayPayment gateway) {
        LoanLedger ledger = accounts.lock(gateway.loanId(), null);
        Loan loan = ledger.loan();
        UUID transactionId = UUID.nameUUIDFromBytes(("mercadopago:" + gateway.id()).getBytes(StandardCharsets.UTF_8));
        Payment existing = savePaymentPort.findByAppTransactionId(transactionId).orElse(null);
        String current = existing == null ? null : existing.getStatus();

        Payment payment = existing != null ? existing : newGatewayPayment(gateway, loan, transactionId);
        payment.setMetadata(metadata(gateway));

        return switch (gateway.status()) {
            case APPROVED -> {
                PaymentReceipt receipt;
                // Un reembolso es definitivo: una notificación atrasada de "aprobado" no lo revive
                if (Payment.STATUS_COMPLETED.equals(current) || Payment.STATUS_REFUNDED.equals(current)) {
                    receipt = new PaymentReceipt(existing, loan, true);
                } else {
                    payment.setStatus(Payment.STATUS_COMPLETED);
                    receipt = settle(payment, ledger, gateway.amount(), approvedOn(gateway));
                }
                // Un reembolso parcial no mueve el préstamo hasta que una persona lo autorice
                if (gateway.refundedAmount() != null && gateway.refundedAmount().signum() > 0
                        && !Payment.STATUS_REFUNDED.equals(current)) {
                    adjustments.detected(ledger, receipt.payment().getId(), gateway.refundedAmount());
                }
                yield receipt;
            }
            case REFUNDED -> {
                if (Payment.STATUS_REFUNDED.equals(current)) {
                    yield new PaymentReceipt(existing, loan, true);
                }
                yield refund(payment, ledger);
            }
            case PENDING, REJECTED -> {
                String target = gateway.status() == GatewayPayment.Status.PENDING
                        ? Payment.STATUS_PENDING : Payment.STATUS_CANCELLED;
                if (Payment.STATUS_COMPLETED.equals(current) || Payment.STATUS_REFUNDED.equals(current)
                        || target.equals(current)) {
                    yield new PaymentReceipt(existing, loan, true);
                }
                payment.setStatus(target);
                payment.setAppliedAmount(BigDecimal.ZERO);
                yield new PaymentReceipt(savePaymentPort.savePayment(payment), loan, false);
            }
        };
    }

    // ==================== Núcleo compartido ====================

    private PaymentReceipt settle(Payment payment, LoanLedger ledger, BigDecimal amount, LocalDate on) {
        Loan loan = ledger.loan();
        payment.setAppliedAmount(BigDecimal.ZERO);
        Payment saved = savePaymentPort.savePayment(payment);

        ledger.applyDueAdvance(on);
        BigDecimal surplusBefore = ledger.surplus();
        ledger.receive(saved.getId(), amount, on);
        // Lo que no tiene destino (la pasarela cobró de más) no cuenta como aplicado al préstamo
        BigDecimal surplus = ledger.surplus().subtract(surplusBefore).max(BigDecimal.ZERO);
        saved.setAppliedAmount(amount.subtract(surplus));
        if (surplus.signum() > 0) {
            saved.setDescription(saved.getDescription() + ". Saldo a favor por devolver: $" + surplus);
            log.warn("Pago con dinero sin destino: préstamo={} importe={}", loan.getId(), surplus);
        }
        saved = savePaymentPort.savePayment(saved);
        accounts.save(ledger);

        log.info("Pago {} registrado: préstamo={} monto={} aplicado={} saldo={}",
                saved.getPaymentCode(), loan.getId(), saved.getAmount(), saved.getAppliedAmount(),
                loan.getOutstandingBalance());
        return new PaymentReceipt(saved, loan, false);
    }

    /** Reembolso total confirmado por la pasarela: se deshace lo aplicado, sin borrar nada. */
    private PaymentReceipt refund(Payment payment, LoanLedger ledger) {
        Loan loan = ledger.loan();
        boolean received = Payment.STATUS_COMPLETED.equals(payment.getStatus());
        BigDecimal applied = payment.getAppliedAmount() != null ? payment.getAppliedAmount() : BigDecimal.ZERO;
        payment.setStatus(Payment.STATUS_REFUNDED);
        payment.setAppliedAmount(BigDecimal.ZERO);
        Payment saved = savePaymentPort.savePayment(payment);
        if (received) {
            BigDecimal remaining = saved.getAmount().subtract(ledger.refunded(saved.getId()));
            if (remaining.signum() > 0) {
                if (applied.signum() > 0 && !loan.acceptsPayments() && !"PAID".equals(loan.getStatus())) {
                    // Refinanciado o cancelado: su saldo ya vive en otro préstamo
                    log.error("Reembolso sobre préstamo {} en estado {}: requiere conciliación manual (pago {})",
                            loan.getId(), loan.getStatus(), saved.getPaymentCode());
                }
                try {
                    ledger.refund(saved.getId(), remaining, applied, null, accounts.today());
                } catch (BusinessRuleException e) {
                    // No se registra nada: la pasarela volverá a avisar mientras alguien no lo concilie
                    log.error("Reembolso de la pasarela que no se puede revertir: préstamo={} pago={}. Requiere "
                            + "conciliación manual", loan.getId(), saved.getPaymentCode());
                    throw e;
                }
                accounts.save(ledger);
            }
            adjustments.closeRequestsFor(loan.getId(), saved.getId());
        }
        return new PaymentReceipt(saved, loan, false);
    }

    /** La mora se corta el día en que la pasarela aprobó el cargo, aunque el aviso llegue después. */
    private LocalDate approvedOn(GatewayPayment gateway) {
        LocalDate today = accounts.today();
        // La pasarela informa la fecha real: se le suma el adelanto de la simulación
        LocalDate approved = gateway.approvedOn() == null ? null : gateway.approvedOn().plusDays(calendar.offsetDays());
        return approved == null || approved.isAfter(today) ? today : approved;
    }

    // ==================== Reglas de cada origen ====================

    private static BigDecimal validAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("El monto del pago debe ser mayor a cero");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El monto admite máximo dos decimales");
        }
        return amount.setScale(2);
    }

    private static PaymentReceipt resend(Payment original, Loan loan, BigDecimal amount) {
        boolean sameOperation = original.getLoanId().equals(loan.getId()) && original.getAmount().compareTo(amount) == 0;
        if (!sameOperation) {
            throw new ConflictException("El identificador de la operación ya se usó en otro pago");
        }
        return new PaymentReceipt(original, loan, true);
    }

    private Payment newGatewayPayment(GatewayPayment gateway, Loan loan, UUID transactionId) {
        Payment payment = new Payment(loan.getId(), gateway.amount(), calendar.now(), "MERCADOPAGO", null, null);
        payment.setSource(Payment.SOURCE_AUTOMATIC);
        payment.setExternalReferenceId(gateway.id());
        payment.setAppTransactionId(transactionId);
        payment.setDescription("Mercado Pago #" + gateway.id() + " (sandbox, simulado)");
        return payment;
    }

    /** Compara contra los datos del cliente en la base, nunca contra lo que envía el propio cobrador. */
    private void verifyVisit(Payment payment, CollectorPayment command, Long clientId) {
        Client client = loadClientPort.loadClientById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));

        boolean hasPositions = command.latitude() != null && command.longitude() != null
                && client.getLatitude() != null && client.getLongitude() != null;
        if (hasPositions) {
            double meters = GeoDistance.meters(command.latitude(), command.longitude(),
                    client.getLatitude(), client.getLongitude());
            payment.recordGpsCheck(client.getLatitude(), client.getLongitude(), meters, meters <= MAX_DISTANCE_METERS);
        }
        if (command.qrCode() != null && !command.qrCode().isBlank()) {
            String scanned = command.qrCode().trim();
            payment.recordQrCheck(scanned, client.getQrToken() != null
                    && client.getQrToken().toString().equalsIgnoreCase(scanned));
        }
    }

    private static String metadata(GatewayPayment gateway) {
        // Valores de catálogo de la pasarela; se limpian para no romper el JSON
        String detail = gateway.statusDetail() == null ? "" : gateway.statusDetail().replaceAll("[^A-Za-z0-9_. -]", "");
        return "{\"provider\":\"MERCADOPAGO\",\"status\":\"" + gateway.status() + "\",\"status_detail\":\"" + detail + "\"}";
    }
}
