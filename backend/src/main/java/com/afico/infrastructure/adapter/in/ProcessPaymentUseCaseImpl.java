package com.afico.infrastructure.adapter.in;

import com.afico.application.dto.request.ProcessPaymentRequest;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.application.port.out.SavePaymentPort;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import com.afico.domain.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@Transactional
@RequiredArgsConstructor
public class ProcessPaymentUseCaseImpl implements com.afico.application.port.in.ProcessPaymentUseCase {

    private final SavePaymentPort savePaymentPort;
    private final SaveLoanPort saveLoanPort;

    @Override
    public Payment processPayment(Long loanId, ProcessPaymentRequest request, java.util.UUID collectorId) {
        if (collectorId == null) {
            throw new IllegalArgumentException("collectorId is required to register a collector payment");
        }
        Loan loan = saveLoanPort.findById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found: " + loanId));

        if (!"ACTIVE".equals(loan.getStatus())) {
            throw new IllegalStateException("Loan is not active: " + loanId);
        }

        BigDecimal amount = request.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Invalid payment amount");
        }

        String paymentMethod = request.getPaymentMethod() != null ? request.getPaymentMethod() : "CASH";
        Double gpsLat = request.getGpsLatitude();
        Double gpsLng = request.getGpsLongitude();

        LocalDateTime paymentDate = request.getPaymentDate() != null
                ? request.getPaymentDate().atStartOfDay()
                : LocalDateTime.now();

        Payment payment = new Payment(loanId, amount, paymentDate, paymentMethod, gpsLat, gpsLng);
        payment.setStatus("COMPLETED");
        payment.setDescription(request.getNotes());
        payment.setSource(Payment.SOURCE_COLLECTOR);
        payment.setCollectorId(collectorId);
        // Cobros offline: la app envia su UUID para que un reenvio no duplique el pago
        if (request.getTemporaryId() != null && !request.getTemporaryId().isBlank()) {
            payment.setAppTransactionId(java.util.UUID.fromString(request.getTemporaryId()));
        }

        Payment savedPayment = savePaymentPort.savePayment(payment);

        loan.setTotalPaid(loan.getTotalPaid().add(amount));
        loan.setOutstandingBalance(loan.getOutstandingBalance().subtract(amount));
        saveLoanPort.saveLoan(loan);

        return savedPayment;
    }
}
