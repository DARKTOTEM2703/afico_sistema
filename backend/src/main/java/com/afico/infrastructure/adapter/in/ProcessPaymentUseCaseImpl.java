package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.out.SavePaymentPort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import com.afico.domain.service.PaymentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ProcessPaymentUseCaseImpl - Input Port Implementation (Application Service)
 * Hexagonal Architecture: Orchestrates domain and output ports.
 * Implements the ProcessPaymentUseCase interface.
 * RF-06: Ensures GPS coordinates are captured and preserved.
 */
@Service
@Transactional
public class ProcessPaymentUseCaseImpl implements ProcessPaymentUseCase {

    @Autowired
    private SavePaymentPort savePaymentPort;

    @Autowired
    private SaveLoanPort saveLoanPort;

    @Autowired
    private PaymentService paymentService;

    @Override
    public Payment processPayment(Long loanId, BigDecimal amount, String paymentMethod,
                                 Double gpsLat, Double gpsLng) {
        // TODO: Validate loan exists and is in ACTIVE status
        // TODO: Validate payment amount is positive
        // TODO: RF-06: Validate GPS coordinates are present

        // Load loan to check status and balance
        Loan loan = saveLoanPort.loadLoanById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found: " + loanId));

        // Create payment domain model
        // RF-06: Payment includes GPS coordinates for audit trail
        Payment payment = new Payment(loanId, amount, LocalDateTime.now(), paymentMethod, gpsLat, gpsLng);
        payment.setStatus("COMPLETED");
        payment.setCreatedAt(LocalDateTime.now());

        // Validate payment using domain service
        // RF-06: GPS validation included
        if (!paymentService.validatePayment(payment)) {
            payment.setStatus("FAILED");
        }

        // TODO: Apply payment to installment
        // TODO: Update loan outstanding balance
        // TODO: Check for overdue payments

        // Persist payment
        // RF-06: GPS coordinates are preserved in persistence adapter
        Payment savedPayment = savePaymentPort.savePayment(payment);

        // Update loan totals
        loan.setTotalPaid(loan.getTotalPaid().add(amount));
        loan.setOutstandingBalance(loan.getOutstandingBalance().subtract(amount));
        saveLoanPort.saveLoan(loan);

        return savedPayment;
    }
}
