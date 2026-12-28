package com.afico.infrastructure.adapter.in;

import com.afico.application.dto.CollectorPayment;
import com.afico.application.dto.GatewayPayment;
import com.afico.application.dto.PaymentReceipt;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.out.LoadClientPort;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.application.port.out.SavePaymentPort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.ForbiddenOperationException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Client;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import com.afico.domain.service.GeoDistance;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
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
    private final SaveLoanPort saveLoanPort;
    private final SaveAmortizationSchedulePort schedulePort;
    private final LoadClientPort loadClientPort;
    private final LoanService loanService;
    private final Clock clock;

    @Override
    public PaymentReceipt registerCollectorPayment(CollectorPayment command) {
        BigDecimal amount = validAmount(command.amount());
        Loan loan = lockLoan(command.loanId());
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
        if (amount.compareTo(loan.getOutstandingBalance()) > 0) {
            throw new BusinessRuleException("El monto excede el saldo pendiente de $" + loan.getOutstandingBalance());
        }

        Payment payment = new Payment(loan.getId(), amount, LocalDateTime.now(clock), command.method(),
                command.latitude(), command.longitude());
        payment.setSource(Payment.SOURCE_COLLECTOR);
        payment.setCollectorId(command.registeredBy());
        payment.setAppTransactionId(transactionId);
        payment.setDescription(command.notes());
        payment.setStatus(Payment.STATUS_COMPLETED);
        verifyVisit(payment, command, loan.getClientId());

        return settle(payment, loan, amount);
    }

    @Override
    public PaymentReceipt syncGatewayPayment(GatewayPayment gateway) {
        Loan loan = lockLoan(gateway.loanId());
        UUID transactionId = UUID.nameUUIDFromBytes(("mercadopago:" + gateway.id()).getBytes(StandardCharsets.UTF_8));
        Payment existing = savePaymentPort.findByAppTransactionId(transactionId).orElse(null);
        String current = existing == null ? null : existing.getStatus();

        if (gateway.status() == GatewayPayment.Status.APPROVED && gateway.refundedAmount() != null
                && gateway.refundedAmount().signum() > 0) {
            log.error("Reembolso parcial en la pasarela, requiere conciliación manual: pago={} préstamo={} reembolsado={}",
                    gateway.id(), loan.getId(), gateway.refundedAmount());
        }

        Payment payment = existing != null ? existing : newGatewayPayment(gateway, loan, transactionId);
        payment.setMetadata(metadata(gateway));

        return switch (gateway.status()) {
            case APPROVED -> {
                // Un reembolso es definitivo: una notificación atrasada de "aprobado" no lo revive
                if (Payment.STATUS_COMPLETED.equals(current) || Payment.STATUS_REFUNDED.equals(current)) {
                    yield new PaymentReceipt(existing, loan, true);
                }
                payment.setStatus(Payment.STATUS_COMPLETED);
                yield settle(payment, loan, applicable(gateway, loan, payment));
            }
            case REFUNDED -> {
                if (Payment.STATUS_REFUNDED.equals(current)) {
                    yield new PaymentReceipt(existing, loan, true);
                }
                yield refund(payment, loan);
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

    private PaymentReceipt settle(Payment payment, Loan loan, BigDecimal applied) {
        payment.setAppliedAmount(applied);
        Payment saved = savePaymentPort.savePayment(payment);
        if (applied.signum() > 0) {
            loan.applyPayment(applied, saved.getPaymentDate().toLocalDate());
            persist(loan);
        }
        log.info("Pago {} registrado: préstamo={} monto={} aplicado={} saldo={}",
                saved.getPaymentCode(), loan.getId(), saved.getAmount(), applied, loan.getOutstandingBalance());
        return new PaymentReceipt(saved, loan, false);
    }

    private PaymentReceipt refund(Payment payment, Loan loan) {
        BigDecimal applied = payment.getAppliedAmount() != null ? payment.getAppliedAmount() : BigDecimal.ZERO;
        boolean wasApplied = Payment.STATUS_COMPLETED.equals(payment.getStatus()) && applied.signum() > 0;
        payment.setStatus(Payment.STATUS_REFUNDED);
        payment.setAppliedAmount(BigDecimal.ZERO);
        Payment saved = savePaymentPort.savePayment(payment);
        if (wasApplied) {
            if (loan.acceptsPayments() || "PAID".equals(loan.getStatus())) {
                loan.revertPayment(applied);
                persist(loan);
            } else {
                // Refinanciado o cancelado: su saldo ya vive en otro préstamo
                log.error("Reembolso sobre préstamo {} en estado {}: requiere conciliación manual (pago {})",
                        loan.getId(), loan.getStatus(), saved.getPaymentCode());
            }
        }
        return new PaymentReceipt(saved, loan, false);
    }

    private void persist(Loan loan) {
        schedulePort.saveSchedules(loan.getSchedule());
        saveLoanPort.saveLoan(loan);
    }

    private Loan lockLoan(Long loanId) {
        Loan loan = saveLoanPort.findByIdForUpdate(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
        if (loan.getSchedule().isEmpty() && loan.acceptsPayments()) {
            // Préstamos anteriores al cronograma: se reconstruye y se refleja lo ya pagado
            LocalDateTime now = LocalDateTime.now(clock);
            BigDecimal alreadyPaid = loan.getTotalPaid();
            var endDate = loan.getEndDate();
            loanService.generateAmortizationSchedule(loan);
            loan.setEndDate(endDate);
            com.afico.domain.service.InstallmentAllocator.apply(loan.getSchedule(), alreadyPaid, now.toLocalDate());
            loan.refreshNextPaymentDate();
        }
        return loan;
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

    /** El dinero de la pasarela ya se cobró: siempre se registra, y lo que exceda el saldo queda por conciliar. */
    private static BigDecimal applicable(GatewayPayment gateway, Loan loan, Payment payment) {
        BigDecimal applied = loan.acceptsPayments()
                ? gateway.amount().min(loan.getOutstandingBalance()) : BigDecimal.ZERO;
        BigDecimal excess = gateway.amount().subtract(applied);
        if (excess.signum() > 0) {
            payment.setDescription(payment.getDescription() + ". Excedente por conciliar: $" + excess);
            log.error("Pago de pasarela con excedente: pago={} préstamo={} excedente={}", gateway.id(), loan.getId(), excess);
        }
        return applied;
    }

    private Payment newGatewayPayment(GatewayPayment gateway, Loan loan, UUID transactionId) {
        Payment payment = new Payment(loan.getId(), gateway.amount(), LocalDateTime.now(clock), "MERCADOPAGO", null, null);
        payment.setSource(Payment.SOURCE_AUTOMATIC);
        payment.setExternalReferenceId(gateway.id());
        payment.setAppTransactionId(transactionId);
        payment.setDescription("Mercado Pago #" + gateway.id());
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
